import socket

import pytest

from day_and_night import __version__
from day_and_night.cli import main


@pytest.mark.parametrize("argument, expected", [("--help", "--no-browser"), ("--version", __version__)])
def test_information(argument, expected, capsys):
    with pytest.raises(SystemExit) as error:
        main([argument])
    assert error.value.code == 0
    assert expected in capsys.readouterr().out


@pytest.mark.parametrize(
    "arguments", [["--port", "abc"], ["--port", "0"], ["--port", "65536"], ["--bad"]]
)
def test_invalid_arguments(arguments):
    with pytest.raises(SystemExit) as error:
        main(arguments)
    assert error.value.code == 2


def test_port_in_use(capsys):
    with socket.socket() as used:
        used.bind(("127.0.0.1", 0))
        used.listen()
        port = used.getsockname()[1]
        assert main(["--port", str(port), "--no-browser"]) == 1
    message = capsys.readouterr().err
    assert str(port) in message and "--port" in message


def test_start_and_interrupt(monkeypatch, capsys):
    opened = []

    class FakeServer:
        def serve_forever(self):
            raise KeyboardInterrupt

        def server_close(self):
            pass

    def make_server(host, port, app, threaded):
        assert host == "127.0.0.1"
        return FakeServer()

    monkeypatch.setattr("werkzeug.serving.make_server", make_server)
    monkeypatch.setattr("webbrowser.open", opened.append)
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        port = probe.getsockname()[1]
    assert main(["--port", str(port)]) == 0
    assert opened == [f"http://127.0.0.1:{port}/"]
    assert main(["--port", str(port), "--no-browser"]) == 0
    assert len(opened) == 1
