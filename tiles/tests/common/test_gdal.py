import pytest

from stonemark_tiles.common.gdal import GdalError, run


def test_successful_command():
    run(["true"])


def test_failing_exit_code():
    with pytest.raises(GdalError):
        run(["false"])


def test_error_message_with_success_exit_code():
    with pytest.raises(GdalError, match="ERROR 1"):
        run(["sh", "-c", "echo 'ERROR 1: qualcosa' >&2; exit 0"])


def test_warning_is_not_an_error():
    run(["sh", "-c", "echo 'Warning 1: innocuo' >&2"])
