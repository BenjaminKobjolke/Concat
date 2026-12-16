// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Concat contributors

//! Portable document paths must survive the ordered durable-save path.

use std::path::{Path, PathBuf};

use concat_doc::Document;
use concat_doc::commands::Command;
use concat_doc::model::{Media, MediaKind};
use serde_json::Value;

use crate::projects::{self, Saved};
use crate::session::{self, PendingSave, Session};

fn text(path: &Path) -> String {
    path.to_string_lossy().into_owned()
}

fn path_in(document: &Document<concat_doc::model::Model>, section: &str, name: &str) -> String {
    let value: Value = serde_json::from_str(&concat_doc::file::write(document)).expect("encodes");
    match section {
        "media" => value[section]
            .as_object()
            .expect("media map")
            .values()
            .find(|item| item["name"] == name)
            .expect("media item")["path"]
            .as_str()
            .expect("media path")
            .to_owned(),
        _ => value[section]
            .as_array()
            .expect("font list")
            .iter()
            .find(|item| item["family"] == name)
            .expect("font item")["path"]
            .as_str()
            .expect("font path")
            .to_owned(),
    }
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

#[test]
fn ordered_save_keeps_media_and_font_paths_portable_without_mutating_the_capture() {
    let scratch = tempfile::tempdir().expect("scratch");
    let info = projects::create(
        &text(scratch.path()),
        "Portable",
        1280,
        720,
        25,
        1,
        [0, 0, 0, 255],
    )
    .expect("creates project");
    let root = PathBuf::from(&info.path);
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
        .expect("adds custom font");

    let older = session.prepare_save(None);
    session
        .apply(&Command::AddTrack { bottom: false })
        .expect("edits after the first capture");
    let newer = session.prepare_save(Some("Newest"));
    let unchanged = concat_doc::file::write(&newer.document);

    assert_eq!(write(&newer), Ok(Saved::Written));
    assert_eq!(write(&older), Ok(Saved::Superseded));

    let document_file = session::document_path(&root);
    let bytes = std::fs::read(&document_file).expect("reads stored document");
    let stored: Value = serde_json::from_slice(&bytes).expect("parses stored document");
    let media_path = stored["media"]
        .as_object()
        .expect("media map")
        .values()
        .find(|item| item["name"] == "clip.mp4")
        .expect("stored media")["path"]
        .as_str()
        .expect("stored media path");
    let font_path = stored["fonts"][0]["path"]
        .as_str()
        .expect("stored font path");
    assert_eq!(media_path, "media/clip.mp4");
    assert_eq!(font_path, "media/custom.ttf");
    assert_eq!(
        concat_doc::file::write(&newer.document),
        unchanged,
        "serializing the capture does not mutate its in-memory paths"
    );
    assert_eq!(
        projects::open(&info.path).expect("reads manifest").name,
        "Newest",
        "the late older capture cannot replace the newer manifest"
    );

    let reopened = Session::open_info(&info).expect("reopens portable document");
    let reopened_document = reopened.document();
    assert!(reopened_document.same_content(&newer.document));
    assert_eq!(
        path_in(&reopened_document, "media", "clip.mp4"),
        text(&media)
    );
    assert_eq!(path_in(&reopened_document, "fonts", "Custom"), text(&font));
}
