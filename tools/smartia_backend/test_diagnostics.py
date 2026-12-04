import unittest
import argparse
import contextlib
import io
from config_check import extract_ports
from db_check import sql_digest
from routes import declarations
from smoke import parse_case, check
from gemini_check import configured
from http.server import HTTPServer, BaseHTTPRequestHandler
from threading import Thread


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        self.send_response(200 if self.path == '/ok' else 401)
        self.end_headers()

    def log_message(self, *args):
        pass


class DiagnosticsTest(unittest.TestCase):
    def test_ports(self):
        self.assertEqual(extract_ports('server.port=8081\nmanage.py runserver 127.0.0.1:8000'), [('Spring Boot', 8081), ('Django', 8000)])

    def test_ignore_invalid_ports(self):
        self.assertEqual(extract_ports('server.port=99999'), [])

    def test_digest(self):
        self.assertEqual(sql_digest(b'abc'), 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad')

    def test_route_locations(self):
        self.assertEqual(declarations('// @GetMapping\n@GetMapping("/areas")\npath("x", view)'), [(2, '@GetMapping("/areas")'), (3, 'path("x", view)')])

    def test_case(self):
        self.assertEqual(parse_case('/api/areas=200'), ('/api/areas', 200))
        for invalid in ('//example.com=200', '/a=700', 'http://example.com=200'):
            with self.assertRaises(argparse.ArgumentTypeError):
                parse_case(invalid)

    def test_gemini_presence(self):
        self.assertFalse(configured('tu_clave'))
        self.assertFalse(configured(' '))
        self.assertTrue(configured('test-placeholder-for-unit-test'))

    def test_http_status(self):
        server = HTTPServer(('127.0.0.1', 0), Handler)
        thread = Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            base = f'http://127.0.0.1:{server.server_port}'
            with contextlib.redirect_stdout(io.StringIO()):
                self.assertTrue(check(base, '/ok', 200))
                self.assertTrue(check(base, '/protected', 401))
                self.assertFalse(check(base, '/protected', 200))
        finally:
            server.shutdown()
            server.server_close()
            thread.join()


if __name__ == '__main__':
    unittest.main()
