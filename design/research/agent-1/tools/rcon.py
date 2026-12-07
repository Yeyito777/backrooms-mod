#!/usr/bin/env python3
"""Tiny RCON client: rcon.py CMD... (each arg one command) or commands on stdin."""
import socket, struct, sys
def pkt(i, t, s):
    b = s.encode() + b"\0\0"
    return struct.pack("<iii", len(b) + 8, i, t) + b
def recv(sock):
    n = struct.unpack("<i", sock.recv(4))[0]
    d = b""
    while len(d) < n: d += sock.recv(n - len(d))
    return d[8:-2].decode(errors="replace")
s = socket.create_connection(("127.0.0.1", 25620))
s.sendall(pkt(1, 3, "backrooms1")); recv(s)
cmds = sys.argv[1:] or [l.strip() for l in sys.stdin if l.strip() and not l.startswith("#")]
for i, c in enumerate(cmds, 2):
    s.sendall(pkt(i, 2, c)); r = recv(s)
    print(f"> {c}\n{r}" if r else f"> {c}")
