// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah and Concat contributors

//! The boundary through which an embedding window may serve live edits.

use crate::{ApiError, EditorView, VideoSettings, wire};
use concat_doc::{
    Document,
    model::{Media, Model},
};

/// A window that opts into handling a caller's edits on its own session.
/// Implementations must dispatch these calls on the window's event loop.
pub trait WindowLink: Send + Sync {
    /// Whether live editing is currently enabled in the window.
    fn enabled(&self) -> bool;

    /// Whether this connection already attached to this window project.
    fn attached(&self, connection: u64, path: &str) -> bool;

    /// Attaches when `path` is the project currently shown in the window.
    fn open(&self, connection: u64, path: &str) -> Result<Option<EditorView>, ApiError>;

    /// Reads the attached window project's current document.
    fn document(&self, connection: u64, path: &str) -> Result<Document<Model>, ApiError>;

    /// Applies a call to the window's open project and returns its updated view.
    fn apply(
        &self,
        connection: u64,
        path: &str,
        command: wire::Command,
    ) -> Result<EditorView, ApiError>;

    /// Imports media into the window's open project.
    fn import(&self, connection: u64, path: &str, media: Media) -> Result<EditorView, ApiError>;

    /// Changes the window project's active timeline format.
    fn set_video(
        &self,
        connection: u64,
        path: &str,
        video: VideoSettings,
    ) -> Result<EditorView, ApiError>;

    /// Undoes the latest step only when this connection owns it.
    fn undo(&self, connection: u64, path: &str) -> Result<EditorView, ApiError>;

    /// Redoes the latest step in the window's session.
    fn redo(&self, connection: u64, path: &str) -> Result<EditorView, ApiError>;

    /// Saves the window's current project.
    fn save(&self, connection: u64, path: &str, name: Option<&str>) -> Result<(), ApiError>;

    /// Ends this connection's attachment to `path`.
    fn close(&self, connection: u64, path: &str) -> bool;

    /// Releases the window attachment held by a disconnected connection.
    fn detach(&self, connection: u64);
}
