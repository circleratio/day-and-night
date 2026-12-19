"""Fixed 365-day calendar (no leap day)."""

from itertools import accumulate

DAYS_IN_MONTH = (31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
DAYS_PER_YEAR = sum(DAYS_IN_MONTH)
_MONTH_START = (0, *accumulate(DAYS_IN_MONTH))


def to_day_index(month: int, day: int) -> int:
    """Convert a date to a day index (Jan 1 = 0, Dec 31 = 364)."""
    if not 1 <= month <= 12 or not 1 <= day <= DAYS_IN_MONTH[month - 1]:
        raise ValueError(f"invalid date: {month}/{day}")
    return _MONTH_START[month - 1] + day - 1


def from_day_index(index: int) -> tuple[int, int]:
    """Convert a day index back to (month, day)."""
    if not 0 <= index < DAYS_PER_YEAR:
        raise ValueError(f"invalid day index: {index}")
    month = next(m for m in range(1, 13) if index < _MONTH_START[m])
    return month, index - _MONTH_START[month - 1] + 1


EQUINOX_INDEX = to_day_index(3, 20)

# Dates closest to each solar longitude in this model (see doc/spec.md)
SEASON_DATES = {
    "春分": (3, 20),
    "夏至": (6, 21),
    "秋分": (9, 22),
    "冬至": (12, 21),
}


def days_since_equinox(index: int) -> int:
    """Days elapsed since the latest March equinox (Mar 20 = 0)."""
    return (index - EQUINOX_INDEX) % DAYS_PER_YEAR
