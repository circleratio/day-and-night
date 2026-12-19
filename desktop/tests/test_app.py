import json

import pytest

from day_and_night.app import create_app, result_table
from day_and_night.calendar365 import to_day_index
from day_and_night.state import SimulationInput


@pytest.fixture(scope="module")
def client():
    return create_app().server.test_client()


def test_page_is_served_without_external_files(client):
    assert client.get("/_dash-layout").status_code == 200
    assert client.get("/_dash-dependencies").status_code == 200
    page = client.get("/").get_data(as_text=True)
    assert "player.js" in page and "https://" not in page


def update_state(client, tilt):
    ids = ("tilt-error", "lat-error", "lon-error", "date-error")
    values = {"tilt": tilt, "lat": "35.68", "lon": "139.77", "month": 6, "day": 21}
    body = {
        "output": "..state.data..." + "...".join(f"{i}.children" for i in ids) + "..",
        "outputs": [
            {"id": "state", "property": "data"},
            *({"id": i, "property": "children"} for i in ids),
        ],
        "inputs": [{"id": k, "property": "value", "value": v} for k, v in values.items()],
        "changedPropIds": ["tilt.value"],
    }
    response = client.post("/_dash-update-component", json=body)
    assert response.status_code == 200
    return response.get_json()["response"]


def test_valid_input_updates_the_state(client):
    response = update_state(client, "45")
    assert response["state"]["data"]["tilt_deg"] == 45
    assert response["tilt-error"]["children"] == ""


def test_invalid_input_keeps_the_previous_state(client):
    response = update_state(client, "100")
    assert "state" not in response
    assert "0～90" in response["tilt-error"]["children"]


def test_result_table_matches_the_requirement_example():
    state = SimulationInput(45, 35.68, 139.77, to_day_index(6, 21))
    text = json.dumps(
        result_table(state), default=lambda c: c.to_plotly_json(), ensure_ascii=False
    )
    for expected in (
        "18時間07分", "5時間53分", "14時間25分", "9時間35分", "+3時間42分", "-3時間42分",
    ):
        assert expected in text
