// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Concat contributors

//! Carried effect copies follow the document that actually reaches disk.

use std::path::{Path, PathBuf};

use concat_doc::commands::{Command, placeholder};
use concat_doc::model::{Effect, Media, MediaKind};
use serde_json::Value;

use crate::projects::{self, Saved};
use crate::session::{self, PendingSave, Session};

const EFFECT: &str = "custom.portable-test";

fn text(path: &Path) -> String {
    path.to_string_lossy().into_owned()
}

fn package(root: &Path) -> PathBuf {
    let folder = root.join("effects").join(EFFECT);
    std::fs::create_dir_all(&folder).expect("package folder");
    std::fs::write(
        folder.join("effect.toml"),
        format!(
            "format = {}\n\n[effect]\nid = \"{EFFECT}\"\nname = \"Portable test\"\nkind = \"filter\"\ncategory = \"Mono\"\nversion = 1\n\n[wgsl]\nentry = \"effect.wgsl\"\n",
            concat_effects::FORMAT
        ),
    )
    .expect("package manifest");
    std::fs::write(
        folder.join("effect.wgsl"),
        "fn effect(uv: vec2<f32>) -> vec4<f32> { return sample(uv); }",
    )
    .expect("package shader");
    folder
}

fn write(pending: &PendingSave) -> Result<Saved, String> {
    projects::save_document_ordered(
        &pending.folder,
        &session::document_path(&pending.folder),
        &pending.name,
        &pending.frame,
        &pending.document,
        pending.ticket,
    )
}

fn with_effect(session: &mut Session, package: &str) -> concat_doc::model::ItemId {
    let media = session
        .apply(&Command::AddMedia {
            media: Media {
                path: "clip.mp4".into(),
                name: "clip.mp4".into(),
                kind: MediaKind::Video,
                ..Media::default()
            },
        })
        .expect("adds media")
        .applied
        .created
        .expect("media id")
        .typed()
        .expect("media");
    let item = session
        .apply(&Command::AddClipAtFirstFree {
            media,
            start: concat_doc::Tick::ZERO,
        })
        .expect("adds clip")
        .applied
        .created
        .expect("clip id")
        .typed()
        .expect("clip");
    session
        .apply(&Command::UpdateClip {
            item,
            patch: concat_doc::commands::ItemPatch {
                effects: Some(vec![Effect::new(placeholder(), package)]),
                ..concat_doc::commands::ItemPatch::default()
            },
        })
        .expect("attaches effect");
    item
}

fn project(scratch: &Path, name: &str) -> (projects::ProjectInfo, PathBuf) {
    let info = projects::create(&text(scratch), name, 1280, 720, 25, 1, [0, 0, 0, 255])
        .expect("creates project");
    let root = PathBuf::from(&info.path);
    (info, root)
}

#[test]
fn an_older_save_cannot_prune_the_newer_documents_effect() {
    let scratch = tempfile::tempdir().expect("scratch");
    let (info, root) = project(scratch.path(), "Ordered");
    let carried = package(&root);
    let mut session = Session::open_info(&info).expect("opens project");
    let older = session.prepare_save(None);
    with_effect(&mut session, EFFECT);
    let newer = session.prepare_save(None);

    assert_eq!(write(&newer), Ok(Saved::Written));
    assert_eq!(write(&older), Ok(Saved::Superseded));
    let stored: Value = serde_json::from_slice(
        &std::fs::read(session::document_path(&root)).expect("stored document"),
    )
    .expect("document JSON");
    assert!(stored.to_string().contains(EFFECT));
    assert!(carried.is_dir(), "newer document's effect remains carried");
}

#[test]
fn carried_effect_and_media_font_paths_make_a_portable_project() {
    let scratch = tempfile::tempdir().expect("scratch");
    let (info, root) = project(scratch.path(), "Portable");
    let carried = package(&root);
    let media = root.join("media").join("clip.mp4");
    let font = root.join("media").join("custom.ttf");
    std::fs::create_dir_all(media.parent().expect("media folder")).expect("creates media folder");
    std::fs::write(&media, b"video").expect("writes media");
    std::fs::write(&font, b"font").expect("writes font");
    let mut session = Session::open_info(&info).expect("opens project");
    session
        .apply(&Command::AddMedia {
            media: Media {
                path: text(&media),
                name: "clip.mp4".into(),
                kind: MediaKind::Video,
                ..Media::default()
            },
        })
        .expect("adds media");
    session
        .apply(&Command::AddFont {
            family: "Custom".into(),
            path: text(&font),
        })
        .expect("adds font");
    with_effect(&mut session, EFFECT);
    assert_eq!(write(&session.prepare_save(None)), Ok(Saved::Written));

    let stored: Value =
        serde_json::from_slice(&std::fs::read(session::document_path(&root)).expect("document"))
            .expect("JSON");
    let paths = stored["media"]
        .as_object()
        .expect("media map")
        .values()
        .next()
        .expect("media")["path"]
        .as_str()
        .expect("media path");
    assert_eq!(paths, "media/clip.mp4");
    assert_eq!(stored["fonts"][0]["path"], "media/custom.ttf");

    let own = scratch.path().join("own");
    let library = scratch.path().join("library");
    std::fs::create_dir_all(&own).expect("own folder");
    std::fs::create_dir_all(&library).expect("library folder");
    let (catalogue, _) = concat_effects::Catalogue::assemble(
        &concat_effects::Sources {
            own: &own,
            library: &library,
            carried: Some(&root.join("effects")),
            recalled: &[],
        },
        &mut |_: &concat_effects::Package| Ok(()),
    );
    assert!(
        catalogue.get(EFFECT).is_some(),
        "catalogue reads project copy"
    );
    assert!(carried.is_dir());
}

#[test]
fn a_failed_newer_save_does_not_prune_the_previous_effect() {
    let scratch = tempfile::tempdir().expect("scratch");
    let (info, root) = project(scratch.path(), "Failed");
    let carried = package(&root);
    let mut session = Session::open_info(&info).expect("opens project");
    let item = with_effect(&mut session, EFFECT);
    assert_eq!(write(&session.prepare_save(None)), Ok(Saved::Written));

    session
        .apply(&Command::UpdateClip {
            item,
            patch: concat_doc::commands::ItemPatch {
                effects: Some(Vec::new()),
                ..Default::default()
            },
        })
        .expect("removes effect from newer capture");
    let pending = session.prepare_save(None);
    let document = session::document_path(&root);
    std::fs::remove_file(&document).expect("clears the document path");
    std::fs::create_dir(&document).expect("blocks document file");
    assert!(write(&pending).is_err());
    assert!(
        carried.is_dir(),
        "failed save leaves previous package untouched"
    );
}
