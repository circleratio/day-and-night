"""Text formatting for the user interface."""

from .astronomy import DayKind, DayLength

KIND_LABELS = {
    DayKind.NORMAL: "",
    DayKind.POLAR_DAY: "白夜",
    DayKind.POLAR_NIGHT: "極夜",
}


def format_duration(minutes: int) -> str:
    hours, rest = divmod(minutes, 60)
    return f"{hours}時間{rest:02d}分"


def format_difference(minutes: int) -> str:
    sign = "+" if minutes > 0 else "-" if minutes < 0 else "±"
    return sign + format_duration(abs(minutes))


def format_day(length: DayLength) -> str:
    """Day length with a polar day/night note when it applies."""
    text = format_duration(length.day_minutes)
    label = KIND_LABELS[length.kind]
    return f"{text}（{label}）" if label else text


def format_tilt(tilt_deg: float) -> str:
    return f"{tilt_deg:g}度"
