import zipfile

import pytest

from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.terrain.tinitaly import extract_tif, tile_name, tile_names, tile_url


def test_tile_name_format():
    assert tile_name(5000, 350) == "w50035_s10"
    assert tile_name(5150, 750) == "w51575_s10"


def test_gran_paradiso_tiles():
    assert tile_names(Bounds(7.10, 45.40, 7.50, 45.65)) == ["w50035_s10", "w50535_s10"]


def test_tile_url():
    assert (
        tile_url("w50035_s10") == "https://tinitaly.pi.ingv.it/data_1.1/w50035_s10/w50035_s10.zip"
    )


def test_extract_tif_keeps_only_the_dem(tmp_path):
    archive = tmp_path / "w50035_s10.zip"
    with zipfile.ZipFile(archive, "w") as zip_file:
        zip_file.writestr("w50035_s10/w50035_s10.tif", b"dem")
        zip_file.writestr("w50035_s10/notes.pdf", b"notes")
    dest = tmp_path / "w50035_s10.tif"
    extract_tif(archive, dest)
    assert dest.read_bytes() == b"dem"


def test_extract_tif_without_dem(tmp_path):
    archive = tmp_path / "broken.zip"
    with zipfile.ZipFile(archive, "w") as zip_file:
        zip_file.writestr("notes.pdf", b"notes")
    with pytest.raises(FileNotFoundError):
        extract_tif(archive, tmp_path / "broken.tif")


def test_names_west_of_1000_km():
    assert tile_name(5050, 400) == "w50540_s10"
    assert tile_name(4650, 950) == "w46595_s10"


def test_name_of_the_tile_at_1000_km():
    assert tile_name(4650, 1000) == "w46510_s10"


def test_names_east_of_1000_km():
    assert tile_name(4650, 1050) == "e46505_s10"
    assert tile_name(4450, 1300) == "e44530_s10"
