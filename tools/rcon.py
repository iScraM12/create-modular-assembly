# Create: Modular Assembly - minimal RCON client for the dev test server (./gradlew runServer). Usage: python3 tools/rcon.py tools/smoke/m2-station.txt
# Written with the help of Claude, an AI assistant by Anthropic.
import socket, struct, sys, time

def packet(req_id, kind, body):
    data = struct.pack('<ii', req_id, kind) + body.encode('utf-8') + b'\x00\x00'
    return struct.pack('<i', len(data)) + data

def read(sock):
    raw = b''
    while len(raw) < 4:
        raw += sock.recv(4 - len(raw))
    (length,) = struct.unpack('<i', raw)
    data = b''
    while len(data) < length:
        data += sock.recv(length - len(data))
    req_id, kind = struct.unpack('<ii', data[:8])
    return req_id, data[8:-2].decode('utf-8', 'replace')

def run(commands, port=25575, password='test'):
    sock = socket.create_connection(('127.0.0.1', port))
    sock.sendall(packet(1, 3, password))
    read(sock)
    for i, cmd in enumerate(commands, start=2):
        if cmd.startswith('#wait '):
            time.sleep(float(cmd.split()[1]))
            continue
        sock.sendall(packet(i, 2, cmd))
        _, body = read(sock)
        print(f'> {cmd}\n{body}' if body else f'> {cmd}')
    sock.close()

if __name__ == '__main__':
    run([line.rstrip('\n') for line in open(sys.argv[1]) if line.strip() and not line.startswith('//')])
