// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah and Concat contributors

//! Contract tests for the window's live edit boundary.

use std::sync::Mutex;
use std::sync::atomic::{AtomicBool, Ordering};

use super::live::WindowLink;
use super::{ApiError, EditorView, ErrorCode, wire::Command};

#[derive(Default)]
struct StandInWindow {
    enabled: AtomicBool,
    calls: Mutex<Vec<(u64, String, &'static str)>>,
    detached: Mutex<Vec<u64>>,
}

impl WindowLink for StandInWindow {
    fn enabled(&self) -> bool {
        self.enabled.load(Ordering::SeqCst)
    }

    fn attached(&self, _connection: u64, _path: &str) -> bool {
        false
    }

    fn open(&self, connection: u64, path: &str) -> Result<Option<EditorView>, ApiError> {
        self.calls
            .lock()
            .expect("calls")
            .push((connection, path.to_owned(), "open"));
        Ok(None)
    }

    fn document(
        &self,
        _connection: u64,
        _path: &str,
    ) -> Result<concat_doc::Document<concat_doc::model::Model>, ApiError> {
        Err(ApiError::new(ErrorCode::Refused, "stand-in"))
    }

    fn apply(
        &self,
        connection: u64,
        path: &str,
        _command: Command,
    ) -> Result<EditorView, ApiError> {
        self.calls
            .lock()
            .expect("calls")
            .push((connection, path.to_owned(), "apply"));
        Err(ApiError::new(ErrorCode::Refused, "stand-in"))
    }

    fn set_video(
        &self,
        connection: u64,
        path: &str,
        _video: crate::VideoSettings,
    ) -> Result<EditorView, ApiError> {
        self.calls
            .lock()
            .expect("calls")
            .push((connection, path.to_owned(), "set_video"));
        Err(ApiError::new(ErrorCode::Refused, "stand-in"))
    }

    fn import(
        &self,
        connection: u64,
        path: &str,
        _media: concat_doc::model::Media,
    ) -> Result<EditorView, ApiError> {
        self.calls
            .lock()
            .expect("calls")
            .push((connection, path.to_owned(), "import"));
        Err(ApiError::new(ErrorCode::Refused, "stand-in"))
    }

    fn undo(&self, connection: u64, path: &str) -> Result<EditorView, ApiError> {
        self.calls
            .lock()
            .expect("calls")
            .push((connection, path.to_owned(), "undo"));
        Err(ApiError::new(ErrorCode::Refused, "stand-in"))
    }

    fn redo(&self, connection: u64, path: &str) -> Result<EditorView, ApiError> {
        self.calls
            .lock()
            .expect("calls")
            .push((connection, path.to_owned(), "redo"));
        Err(ApiError::new(ErrorCode::Refused, "stand-in"))
    }

    fn save(&self, _connection: u64, _path: &str, _name: Option<&str>) -> Result<(), ApiError> {
        Ok(())
    }

    fn close(&self, _connection: u64, _path: &str) -> bool {
        false
    }

    fn detach(&self, connection: u64) {
        self.detached.lock().expect("detached").push(connection);
    }
}

#[test]
fn the_window_receives_connection_identity_and_detaches_it_on_disconnect() {
    let window = StandInWindow::default();
    assert!(!window.enabled(), "live access starts disabled");
    window.enabled.store(true, Ordering::SeqCst);
    let _ = window.apply(27, "project", Command::AddTrack { bottom: true });
    let _ = window.undo(27, "project");
    window.detach(27);

    assert_eq!(
        *window.calls.lock().expect("calls"),
        vec![
            (27, "project".to_owned(), "apply"),
            (27, "project".to_owned(), "undo"),
        ]
    );
    assert_eq!(*window.detached.lock().expect("detached"), vec![27]);
}
