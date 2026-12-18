//! Transport-level coverage for JSON connection ownership.


// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah and Concat contributors

use std::io::{BufRead, BufReader, Write};
use std::net::{SocketAddr, TcpStream};
use std::time::Duration;

use concat_api::{Api, AppDirs};
use concat_server::{Config, Server};
use serde_json::{Value, json};

const TOKEN: &str = "a sufficiently long connection ownership test token";

struct Caller {
    reader: BufReader<TcpStream>,
    writer: TcpStream,
}

impl Caller {
    fn connect(address: SocketAddr, token: &str) -> Self {
        let stream = TcpStream::connect(address).expect("connects");
        stream
            .set_read_timeout(Some(Duration::from_secs(5)))
            .expect("bounded reads");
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
        loop {
            let mut line = String::new();
            self.reader.read_line(&mut line).expect("bounded reply");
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

    let path = scratch.path().join("Ownership").to_string_lossy().into_owned();
    let created = owner.send(
        7,
        "project.create",
        json!({ "location": path, "name": "Ownership", "video": null }),
    );
    assert!(created.get("result").is_some(), "{created}");
    let opened = owner.send(8, "project.open", json!({ "path": path }));
    assert!(opened.get("result").is_some(), "{opened}");
    let path = path;
    let edit = json!({ "path": path, "command": { "op": "addTrack", "bottom": true } });
    let applied = owner.send(41, "edit.apply", edit);
    assert!(applied.get("result").is_some(), "{applied}");

    // Both clients use request id 42. Ownership must follow their socket,
    // not this JSON-RPC id, which is only local to each connection.
    let undo = json!({ "path": path });
    let refused = other.send(42, "edit.undo", undo.clone());
    assert!(refused.get("error").is_some(), "{refused}");
    let undone = owner.send(42, "edit.undo", undo);
    assert!(undone.get("result").is_some(), "{undone}");

    server.stop();
}





