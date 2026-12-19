"""Command line entry point."""

import argparse
import logging
import socket
import sys
import webbrowser

from . import __version__

HOST = "127.0.0.1"
DEFAULT_PORT = 8050


def _port(text: str) -> int:
    try:
        port = int(text)
    except ValueError:
        port = 0
    if not 1 <= port <= 65535:
        raise argparse.ArgumentTypeError(f"1～65535の整数を指定してください: {text}")
    return port


def _parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="day-and-night",
        description="地軸の傾きと昼夜の長さの関係を調べるシミュレータをブラウザで開きます。",
        add_help=False,
    )
    parser.add_argument(
        "--port", type=_port, default=DEFAULT_PORT, help="使用するポート（既定値: %(default)s）"
    )
    parser.add_argument("--no-browser", action="store_true", help="ブラウザを自動で開かない")
    parser.add_argument("--help", action="help", help="使いかたを表示して終了する")
    parser.add_argument(
        "--version", action="version", version=f"%(prog)s {__version__}",
        help="バージョンを表示して終了する",
    )
    return parser


def check_port(port: int) -> None:
    """Raise OSError if the port cannot be used."""
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
        # Windows may otherwise let two servers share one port
        if hasattr(socket, "SO_EXCLUSIVEADDRUSE"):
            probe.setsockopt(socket.SOL_SOCKET, socket.SO_EXCLUSIVEADDRUSE, 1)
        else:
            probe.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        probe.bind((HOST, port))


def main(argv: list[str] | None = None) -> int:
    args = _parser().parse_args(argv)
    try:
        check_port(args.port)
    except OSError as error:
        print(
            f"エラー: ポート{args.port}を使用できません（使用中の可能性があります）: {error}\n"
            "--port で別のポートを指定してください。",
            file=sys.stderr,
        )
        return 1

    # Imported late so that --help and errors respond quickly
    from werkzeug.serving import make_server

    from .app import create_app

    logging.getLogger("werkzeug").setLevel(logging.ERROR)
    server = make_server(HOST, args.port, create_app().server, threaded=True)
    url = f"http://{HOST}:{args.port}/"
    print(f"{url} で起動しました。終了するには Ctrl+C を押してください。", flush=True)
    if not args.no_browser:
        webbrowser.open(url)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0
