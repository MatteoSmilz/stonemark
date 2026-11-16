import io
import os
import tarfile

import pytest

from stonemark_tiles.common.download import extract_executable


def make_archive(path, files):
    with tarfile.open(path, "w:gz") as tar:
        for name, content in files.items():
            info = tarfile.TarInfo(name)
            info.size = len(content)
            tar.addfile(info, io.BytesIO(content))


def test_extract_executable(tmp_path):
    archive = tmp_path / "tool.tar.gz"
    make_archive(archive, {"pmtiles": b"binary", "README.md": b"docs"})
    dest = tmp_path / "pmtiles-1.0"
    extract_executable(archive, "pmtiles", dest)
    assert dest.read_bytes() == b"binary"
    assert os.access(dest, os.X_OK)
    assert not (tmp_path / "README.md").exists()


def test_extract_missing_member(tmp_path):
    archive = tmp_path / "tool.tar.gz"
    make_archive(archive, {"other": b"x"})
    with pytest.raises(KeyError):
        extract_executable(archive, "pmtiles", tmp_path / "pmtiles")
