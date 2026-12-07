from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
PACING = ROOT / "android/app/src/main/java/dev/kartpad/android/KartPadFramePacing.kt"
SURFACE = ROOT / "android/app/src/main/java/dev/kartpad/android/KartPadSurface.kt"


def test_surface_pacing_tracks_active_interpolation_target() -> None:
    pacing = PACING.read_text()
    surface = SURFACE.read_text()
    assert "120 -> 120f" in pacing
    assert "180 -> 180f" in pacing
    assert "else -> GAME_HZ" in pacing
    assert "activeFrameInterpolationFps(context)" in surface
    assert "KartPadFramePacing.apply(" in surface


def test_pacing_is_not_hard_coded_to_60_hz() -> None:
    pacing = PACING.read_text()
    assert "setFrameRate(\n                    requestedHz" in pacing
    assert "setFrameRate(requestedHz" in pacing
