import os

from stonemark_tiles.common import cache


def test_a_file_is_made_once_and_again_when_an_input_changes(tmp_path):
    source = tmp_path / "source.txt"
    output = tmp_path / "output.txt"
    source.write_text("a")
    calls = []

    def make(out):
        calls.append(out.name)
        out.write_text(source.read_text())

    cache.produce(output, [source], make)
    cache.produce(output, [source], make)
    assert calls == ["output.tmp.txt"]

    later = output.stat().st_mtime + 10
    source.write_text("b")
    os.utime(source, (later, later))
    cache.produce(output, [source], make)
    assert calls == ["output.tmp.txt", "output.tmp.txt"]
    assert output.read_text() == "b"


def test_an_interrupted_make_leaves_no_output(tmp_path):
    output = tmp_path / "output.txt"

    def broken(out):
        out.write_text("a metà")
        raise RuntimeError("interrotto")

    try:
        cache.produce(output, [], broken)
    except RuntimeError:
        pass
    assert not output.exists()
