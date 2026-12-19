"""The files exported for the mobile version must match the current calculation."""

import importlib.util
import json
from pathlib import Path

import pytest

SCRIPT = Path(__file__).parents[1] / "tools/export_mobile_data.py"
spec = importlib.util.spec_from_file_location("export_mobile_data", SCRIPT)
export = importlib.util.module_from_spec(spec)
spec.loader.exec_module(export)


@pytest.mark.parametrize(
    ("path", "build"),
    [(export.COASTLINE, export.build_coastline), (export.FIXTURES, export.build_fixtures)],
    ids=["coastline", "fixtures"],
)
def test_exported_file_is_current(path, build):
    exported = json.loads(path.read_text(encoding="utf-8"))
    assert exported == build(), "run: python tools/export_mobile_data.py"
