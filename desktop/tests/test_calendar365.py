import pytest

from day_and_night.calendar365 import days_since_equinox, from_day_index, to_day_index


def test_round_trip_covers_the_whole_year():
    dates = [from_day_index(i) for i in range(365)]
    assert len(set(dates)) == 365
    assert [to_day_index(*d) for d in dates] == list(range(365))
    assert dates[0] == (1, 1) and dates[58] == (2, 28) and dates[59] == (3, 1)
    assert dates[-1] == (12, 31)


@pytest.mark.parametrize("date", [(2, 29), (4, 31), (0, 1), (13, 1), (1, 0)])
def test_invalid_dates(date):
    with pytest.raises(ValueError):
        to_day_index(*date)


@pytest.mark.parametrize("index", [-1, 365])
def test_invalid_index(index):
    with pytest.raises(ValueError):
        from_day_index(index)


def test_days_since_equinox():
    assert days_since_equinox(to_day_index(3, 20)) == 0
    assert days_since_equinox(to_day_index(3, 19)) == 364
    assert days_since_equinox(to_day_index(12, 31)) == 286
