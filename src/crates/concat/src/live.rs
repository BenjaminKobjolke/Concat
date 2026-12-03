// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah and Concat contributors

//! Live API calls applied to the session already shown in the window.

use std::collections::BTreeMap;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex, mpsc};

use concat_api::live::WindowLink;
use concat_api::{ApiError, EditorView, ErrorCode, VideoSettings};
use concat_doc::commands::Command as DocCommand;

use crate::host::Shell;
use crate::studio::{Models, Studio};
use crate::ui::App;

pub(crate) struct WindowLiveLink {
    enabled: Arc<AtomicBool>,
    attachments: Arc<Mutex<BTreeMap<u64, String>>>,
}

impl WindowLiveLink {
    pub(crate) fn new(enabled: Arc<AtomicBool>) -> Self {
        Self {
            enabled,
            attachments: Arc::new(Mutex::new(BTreeMap::new())),
        }
    }
}

impl WindowLink for WindowLiveLink {
    fn enabled(&self) -> bool {
        self.enabled.load(Ordering::SeqCst)
    }

    fn attached(&self, connection: u64, path: &str) -> bool {
        self.attachments
            .lock()
            .ok()
            .and_then(|items| items.get(&connection).cloned())
            .is_some_and(|attached| same_path(&attached, path))
    }

    fn open(&self, connection: u64, path: &str) -> Result<Option<EditorView>, ApiError> {
        if !self.enabled() {
            return Ok(None);
        }
        let path = path.to_owned();
        let attachments = Arc::clone(&self.attachments);
        on_window(move |studio, app, models| {
            let Some(session) = studio
                .session
                .as_ref()
                .filter(|session| same_path(session.path(), &path))
            else {
                return Ok(None);
            };
            let project_name = session.name().to_owned();
            let view = concat_api::view_for_session(session);
            attachments
                .lock()
                .map_err(|_| failed("the live connection list is unavailable"))?
                .insert(connection, path);
            studio.live_connections = attachments
                .lock()
                .map_err(|_| failed("the live connection list is unavailable"))?
                .len();
            studio.live_project_name = Some(project_name);
            studio.publish(&app, models);
            Ok(Some(view))
        })
        .map_err(failed)?
    }

    fn document(
        &self,
        _connection: u64,
        path: &str,
    ) -> Result<concat_doc::Document<concat_doc::model::Model>, ApiError> {
        if !self.enabled() {
            return Err(refused("live editing is turned off"));
        }
        let path = path.to_owned();
        on_window(move |studio, _, _| Ok(matching_session(studio, &path)?.document().clone()))
            .map_err(failed)?
    }

    fn apply(
        &self,
        connection: u64,
        path: &str,
        command: concat_api::wire::Command,
    ) -> Result<EditorView, ApiError> {
        if !self.enabled() {
            return Err(refused("live editing is turned off"));
        }
        let path = path.to_owned();
        let attachments = Arc::clone(&self.attachments);
        on_window(move |studio, app, models| {
            let session = matching_session(studio, &path)?;
            let command = concat_api::wire::to_doc(&session.document(), &command)
                .map_err(ApiError::invalid)?;
            studio.apply_live(connection, command).map_err(refused)?;
            let view = concat_api::view_for_session(
                studio.session.as_ref().expect("session remains open"),
            );
            let count = {
                let mut attachments = attachments
                    .lock()
                    .map_err(|_| failed("the live connection list is unavailable"))?;
                attachments.insert(connection, path);
                attachments.len()
            };
            studio.live_connections = count;
            if studio.live_project_name.is_none() {
                studio.live_project_name = studio
                    .session
                    .as_ref()
                    .map(|session| session.name().to_owned());
            }
            studio.publish(&app, models);
            Ok(view)
        })
        .map_err(failed)?
    }

    fn set_video(
        &self,
        connection: u64,
        path: &str,
        video: VideoSettings,
    ) -> Result<EditorView, ApiError> {
        if !self.enabled() {
            return Err(refused("live editing is turned off"));
        }
        let path = path.to_owned();
        let attachments = Arc::clone(&self.attachments);
        on_window(move |studio, app, models| {
            let frame = video.doc().map_err(ApiError::invalid)?;
            let session = matching_session(studio, &path)?;
            let sequence = session
                .showing()
                .ok_or_else(|| refused("There is no timeline open"))?;
            studio
                .apply_live(connection, DocCommand::SetTimelineVideo { sequence, frame })
                .map_err(refused)?;
            let view = concat_api::view_for_session(
                studio.session.as_ref().expect("session remains open"),
            );
            let count = {
                let mut attachments = attachments
                    .lock()
                    .map_err(|_| failed("the live connection list is unavailable"))?;
                attachments.insert(connection, path);
                attachments.len()
            };
            studio.live_connections = count;
            studio.publish(&app, models);
            Ok(view)
        })
        .map_err(failed)?
    }

    fn import(
        &self,
        connection: u64,
        path: &str,
        media: concat_doc::model::Media,
    ) -> Result<EditorView, ApiError> {
        if !self.enabled() {
            return Err(refused("live editing is turned off"));
        }
        let path = path.to_owned();
        let attachments = Arc::clone(&self.attachments);
        on_window(move |studio, app, models| {
            matching_session(studio, &path)?;
            studio
                .apply_live(connection, DocCommand::AddMedia { media })
                .map_err(refused)?;
            let view = concat_api::view_for_session(
                studio.session.as_ref().expect("session remains open"),
            );
            let count = {
                let mut attachments = attachments
                    .lock()
                    .map_err(|_| failed("the live connection list is unavailable"))?;
                attachments.insert(connection, path);
                attachments.len()
            };
            studio.live_connections = count;
            studio.publish(&app, models);
            Ok(view)
        })
        .map_err(failed)?
    }

    fn undo(&self, connection: u64, path: &str) -> Result<EditorView, ApiError> {
        if !self.enabled() {
            return Err(refused("live editing is turned off"));
        }
        let path = path.to_owned();
        let attachments = Arc::clone(&self.attachments);
        on_window(move |studio, app, models| {
            matching_session(studio, &path)?;
            studio.undo_live(connection).map_err(refused)?;
            let view = concat_api::view_for_session(
                studio.session.as_ref().expect("session remains open"),
            );
            let count = {
                let mut attachments = attachments
                    .lock()
                    .map_err(|_| failed("the live connection list is unavailable"))?;
                attachments.insert(connection, path);
                attachments.len()
            };
            studio.live_connections = count;
            studio.publish(&app, models);
            Ok(view)
        })
        .map_err(failed)?
    }

    fn redo(&self, connection: u64, path: &str) -> Result<EditorView, ApiError> {
        if !self.enabled() {
            return Err(refused("live editing is turned off"));
        }
        let path = path.to_owned();
        let attachments = Arc::clone(&self.attachments);
        on_window(move |studio, app, models| {
            matching_session(studio, &path)?;
            studio.redo();
            let view = concat_api::view_for_session(
                studio.session.as_ref().expect("session remains open"),
            );
            let count = {
                let mut attachments = attachments
                    .lock()
                    .map_err(|_| failed("the live connection list is unavailable"))?;
                attachments.insert(connection, path);
                attachments.len()
            };
            studio.live_connections = count;
            studio.publish(&app, models);
            Ok(view)
        })
        .map_err(failed)?
    }

    fn save(&self, _connection: u64, path: &str, name: Option<&str>) -> Result<(), ApiError> {
        if !self.enabled() {
            return Err(refused("live editing is turned off"));
        }
        let path = path.to_owned();
        let name = name.map(str::to_owned);
        on_window(move |studio, _app, _models| {
            let session = matching_session_mut(studio, &path)?;
            session.save(name.as_deref()).map_err(ApiError::failed)?;
            Ok(())
        })
        .map_err(failed)?
    }

    fn close(&self, connection: u64, path: &str) -> bool {
        let mut removed = false;
        if let Ok(mut attachments) = self.attachments.lock()
            && attachments
                .get(&connection)
                .is_some_and(|attached| same_path(attached, path))
        {
            attachments.remove(&connection);
            removed = true;
        }
        if removed {
            self.publish_attachment_count();
        }
        removed
    }

    fn detach(&self, connection: u64) {
        if let Ok(mut attachments) = self.attachments.lock() {
            attachments.remove(&connection);
        }
        self.publish_attachment_count();
    }
}

impl WindowLiveLink {
    fn publish_attachment_count(&self) {
        let count = self
            .attachments
            .lock()
            .map(|items| items.len())
            .unwrap_or(0);
        let _ = on_window(move |studio, app, models| {
            studio.live_connections = count;
            if count == 0 {
                studio.live_project_name = None;
            }
            studio.publish(&app, models);
        });
    }
}

fn on_window<T: Send + 'static>(
    work: impl FnOnce(&mut Studio, App, &Models) -> T + Send + 'static,
) -> Result<T, String> {
    let (answer, wait) = mpsc::channel();
    slint::invoke_from_event_loop(move || {
        Shell::with(|shell, app| {
            let mut studio = shell.studio.borrow_mut();
            let result = work(&mut studio, app, &shell.models);
            let _ = answer.send(result);
        });
    })
    .map_err(|error| error.to_string())?;
    wait.recv().map_err(|error| error.to_string())
}

fn matching_session<'a>(
    studio: &'a Studio,
    path: &str,
) -> Result<&'a concat_host::Session, ApiError> {
    studio
        .session
        .as_ref()
        .filter(|session| same_path(session.path(), path))
        .ok_or_else(|| ApiError::new(ErrorCode::NotOpen, "that project is not open in the window"))
}

fn matching_session_mut<'a>(
    studio: &'a mut Studio,
    path: &str,
) -> Result<&'a mut concat_host::Session, ApiError> {
    studio
        .session
        .as_mut()
        .filter(|session| same_path(session.path(), path))
        .ok_or_else(|| ApiError::new(ErrorCode::NotOpen, "that project is not open in the window"))
}

fn same_path(left: &str, right: &str) -> bool {
    let left = std::fs::canonicalize(left).unwrap_or_else(|_| left.into());
    let right = std::fs::canonicalize(right).unwrap_or_else(|_| right.into());
    left == right
}

fn refused(message: impl Into<String>) -> ApiError {
    ApiError::new(ErrorCode::Refused, message)
}

fn failed(message: impl Into<String>) -> ApiError {
    ApiError::new(ErrorCode::Failed, message)
}
