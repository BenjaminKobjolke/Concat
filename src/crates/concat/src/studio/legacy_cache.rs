// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah and Concat contributors

//! The scrub copies earlier builds wrote into `cache/proxy` on import:
//! gigabytes nothing reads any more, let go once the project is whole.

use std::io;
use std::path::{Path, PathBuf};

use concat_doc::Document;
use concat_doc::model::Model;

use crate::doc_view;
use crate::panes::relink;

/// Removes the project's scrub copies on a worker; see [`remove`].
pub(super) fn remove_in_background(project: PathBuf, doc: Document<Model>) {
    crate::host::spawn_detached(move || match remove(&project, doc.tables()) {
        Ok(true) => log::debug!(
            "project: old scrub copies removed from {}",
            project.display()
        ),
        Ok(false) => {}
        Err(error) => log::warn!(
            "project: old scrub copies in {} were not removed: {error}",
            project.display()
        ),
    });
}

/// Removes `cache/proxy` from `project`, and says whether it did. The
/// folder stays while a file of the bin is missing - its copy may be all
/// that is left of it - and while the document uses a file inside it.
fn remove(project: &Path, doc: &Model) -> io::Result<bool> {
    let folder = project.join("cache").join("proxy");
    if !folder.is_dir() || !relink::missing_media(doc).is_empty() {
        return Ok(false);
    }
    // Compared resolved too: a path may spell the folder another way. One
    // that will not resolve is compared as it is written.
    let resolved = |path: &Path| path.canonicalize().unwrap_or_else(|_| path.to_owned());
    let real_folder = resolved(&folder);
    let used = doc_view::bin(doc)
        .map(|(_, media)| &media.path)
        .chain(doc.fonts.iter().map(|font| &font.path))
        .map(Path::new)
        .any(|path| path.starts_with(&folder) || resolved(path).starts_with(&real_folder));
    if used {
        return Ok(false);
    }
    std::fs::remove_dir_all(&folder)?;
    Ok(true)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::doc_view::bench::Bench;
    use concat_doc::commands::Command;
    use concat_doc::model::{Media, MediaKind};

    /// A project folder with an old scrub copy, and its own files beside it.
    struct Project {
        root: PathBuf,
        bench: Bench,
    }

    impl Project {
        fn new(label: &str) -> Self {
            let root = std::env::temp_dir().join(format!(
                "concat-legacy-cache-{label}-{}",
                std::process::id()
            ));
            let _ = std::fs::remove_dir_all(&root);
            let project = Self {
                root,
                bench: Bench::new(),
            };
            for file in KEPT.into_iter().chain([COPY]) {
                let path = project.path(file);
                std::fs::create_dir_all(path.parent().expect("a folder")).expect("makes folders");
                std::fs::write(path, file).expect("writes a file");
            }
            project
        }

        fn path(&self, file: &str) -> PathBuf {
            self.root.join(file)
        }

        fn with_media(mut self, file: &str) -> Self {
            let path = self.path(file).to_string_lossy().into_owned();
            self.bench.apply(&Command::AddMedia {
                media: Media {
                    name: path.clone(),
                    path,
                    kind: MediaKind::Video,
                    ..Media::default()
                },
            });
            self
        }

        fn with_font(mut self, file: &str) -> Self {
            self.bench.apply(&Command::AddFont {
                family: "Own".to_owned(),
                path: self.path(file).to_string_lossy().into_owned(),
            });
            self
        }

        fn remove(&self) -> bool {
            remove(&self.root, self.bench.doc()).expect("no file is in the way")
        }
    }

    impl Drop for Project {
        fn drop(&mut self) {
            let _ = std::fs::remove_dir_all(&self.root);
        }
    }

    const COPY: &str = "cache/proxy/take.mp4";
    const KEPT: [&str; 5] = [
        "media/take.mp4",
        "media/own.ttf",
        "effects/glow/effect.toml",
        "cache/freeze-1.png",
        "project.concat",
    ];

    #[test]
    fn a_missing_source_keeps_the_old_copies() {
        let project = Project::new("missing")
            .with_media("media/take.mp4")
            .with_media("media/gone.mp4");
        assert!(!project.remove());
        assert_eq!(
            std::fs::read(project.path(COPY)).expect("the copy stays"),
            COPY.as_bytes()
        );
    }

    #[test]
    fn a_whole_project_loses_only_the_old_copies() {
        let project = Project::new("whole")
            .with_media("media/take.mp4")
            .with_font("media/own.ttf");
        assert!(project.remove());
        assert!(!project.path("cache/proxy").exists());
        for file in KEPT {
            assert!(project.path(file).is_file(), "{file}");
        }
        assert!(!project.remove(), "nothing left is nothing to do");
    }

    #[test]
    fn a_file_the_document_uses_keeps_the_folder() {
        let media = Project::new("used-media").with_media(COPY);
        let font = Project::new("used-font").with_font(COPY);
        // The same file by another spelling, as a hand-made link has it.
        let spelled = Project::new("used-spelled").with_media("media/../cache/proxy/take.mp4");
        for project in [media, font, spelled] {
            assert!(!project.remove());
            assert!(project.path(COPY).is_file());
        }
    }
}
