//! Transport-level coverage for JSON connection ownership.
// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah and Concat contributors

use std::io::{BufRead, BufReader, Write};
use std::net::{SocketAddr, TcpStream};
use std::time::{Duration, Instant};

use concat_api::{Api, AppDirs};
use concat_server::{Config, Server};
use serde_json::{Value, json};

const TOKEN: &str = "a sufficiently long connection ownership test token";
const DEADLINE: Duration = Duration::from_secs(5);

struct Caller {
    reader: BufReader<TcpStream>,
    writer: TcpStream,
}

impl Caller {
    fn connect(address: SocketAddr, token: &str) -> Self {
        let stream = TcpStream::connect_timeout(&address, DEADLINE).expect("connects in time");
        stream
            .set_write_timeout(Some(DEADLINE))
            .expect("bounded writes");
        let writer = stream.try_clone().expect("clones writer");
        let mut caller = Self {
            reader: BufReader::new(stream),
            writer,
        };
        let reply = caller.send(1, "auth", json!({ "token": token }));
        assert!(reply.get("result").is_some(), "{reply}");
        caller
    }

    fn send(&mut self, id: u64, method: &str, params: Value) -> Value {
        let request = json!({ "jsonrpc": "2.0", "id": id, "method": method, "params": params });
        writeln!(self.writer, "{request}").expect("writes request");
        self.writer.flush().expect("flushes request");
        // One deadline per request, so a stream of events cannot keep the wait alive.
        let deadline = Instant::now() + DEADLINE;
        loop {
            let remaining = deadline.saturating_duration_since(Instant::now());
            assert!(!remaining.is_zero(), "no reply to request {id} in time");
            self.reader
                .get_ref()
                .set_read_timeout(Some(remaining))
                .expect("bounded reads");
            let mut line = String::new();
            let bytes = self.reader.read_line(&mut line).expect("bounded reply");
            assert_ne!(bytes, 0, "connection closed before reply to request {id}");
            let reply: Value = serde_json::from_str(&line).expect("JSON-RPC reply");
            if reply.get("id") == Some(&json!(id)) {
                return reply;
            }
        }
    }
}

#[test]
fn edit_undo_belongs_to_authenticated_transport_connection() {
    let scratch = tempfile::tempdir().expect("temporary project storage");
    let dirs = AppDirs {
        config: scratch.path().join("config"),
        data: scratch.path().join("data"),
    };
    let server = Server::start(
        Config {
            json: Some("127.0.0.1:0".parse().expect("loopback address")),
            token: Some(TOKEN.to_owned()),
            roots: vec![scratch.path().to_path_buf()],
            ..Config::default()
        },
        move |events| Ok(Api::with_dirs(dirs, events)),
    )
    .expect("starts server");
    let address = server.json_addr().expect("bound address");
    let mut owner = Caller::connect(address, TOKEN);
    let mut other = Caller::connect(address, TOKEN);

    let location = scratch.path().to_string_lossy().into_owned();
    let path = scratch
        .path()
        .join("Ownership")
        .to_string_lossy()
        .into_owned();
    let created = owner.send(
        7,
        "project.create",
        json!({ "location": location, "name": "Ownership", "video": null }),
    );
    assert!(created["result"].is_object(), "{created}");
    let before_edit = owner.send(39, "project.get", json!({ "path": path }));
    assert!(
        before_edit["result"]["project"].is_object(),
        "{before_edit}"
    );
    let edit = json!({ "path": path, "command": { "op": "addTrack", "bottom": true } });
    let applied = owner.send(41, "edit.apply", edit);
    assert!(applied.get("result").is_some(), "{applied}");

    let before_refusal = owner.send(40, "project.get", json!({ "path": path }));
    assert!(
        before_refusal["result"]["canUndo"]
            .as_bool()
            .unwrap_or(false),
        "{before_refusal}"
    );

    // Both clients use request id 41. Ownership must follow their socket,
    // not this JSON-RPC id, which is only local to each connection.
    let undo = json!({ "path": path });
    let refused = other.send(41, "edit.undo", undo.clone());
    assert_eq!(refused["id"], 41, "{refused}");
    assert_eq!(refused["error"]["code"], -32003, "{refused}");
    assert_eq!(refused["error"]["data"]["code"], "refused", "{refused}");
    let after_refusal = owner.send(43, "project.get", json!({ "path": path }));
    assert_eq!(
        after_refusal["result"]["project"], before_refusal["result"]["project"],
        "refused undo changed the project: {after_refusal}"
    );
    assert!(
        after_refusal["result"]["canUndo"]
            .as_bool()
            .unwrap_or(false),
        "{after_refusal}"
    );

    // The owner can still undo, using a distinct request id.
    let undone = owner.send(42, "edit.undo", undo);
    assert!(undone["result"].is_object(), "{undone}");
    assert_eq!(undone["result"]["canUndo"], false, "{undone}");
    // Compare lanes only: undo keeps the id counter (`mint`) advanced so ids are never reused.
    assert_eq!(
        undone["result"]["project"]["lanes"], before_edit["result"]["project"]["lanes"],
        "{undone}"
    );

    server.stop();
}
