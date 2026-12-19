import sys
from pathlib import Path

import geopandas
import matplotlib.pyplot as plt
import numpy
import rasterio
from matplotlib.patches import Patch
from pyproj import Transformer
from rasterio.enums import Resampling
from rasterio.vrt import WarpedVRT
from rasterio.windows import from_bounds
from shapely import wkt

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "tiles" / "build"
OUTPUT = ROOT / "docs" / "map" / "img"
WEB = "EPSG:3857"
TO_WEB = Transformer.from_crs("EPSG:4326", WEB, always_xy=True)

PAPER = "#f4f1ea"
BUILDING = "#6b6359"
BUILT_AREA = "#e8590c"
GLACIER = "#d6e8f2"


def web_bounds(
    west: float, south: float, east: float, north: float
) -> tuple[float, float, float, float]:
    x0, y0 = TO_WEB.transform(west, south)
    x1, y1 = TO_WEB.transform(east, north)
    return x0, y0, x1, y1


def read_raster(path: Path, bounds: tuple, bands) -> numpy.ndarray:
    with (
        rasterio.open(path) as source,
        WarpedVRT(source, crs=WEB, resampling=Resampling.bilinear) as vrt,
    ):
        window = from_bounds(*bounds, transform=vrt.transform)
        return vrt.read(bands, window=window)


def read_shapes(path: Path, lonlat: tuple) -> geopandas.GeoSeries:
    return geopandas.read_file(path, bbox=lonlat).to_crs(WEB).geometry


def frame(ax, bounds: tuple) -> None:
    ax.set_xlim(bounds[0], bounds[2])
    ax.set_ylim(bounds[1], bounds[3])
    ax.set_facecolor(PAPER)
    ax.set_xticks([])
    ax.set_yticks([])
    for spine in ax.spines.values():
        spine.set_visible(False)


def save(fig, name: str) -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    path = OUTPUT / f"{name}.webp"
    fig.savefig(path, dpi=110, bbox_inches="tight", pad_inches=0.05, pil_kwargs={"quality": 85})
    plt.close(fig)
    print(f"Salvata {path.relative_to(ROOT)}")


def built_areas() -> None:
    lonlat = (10.15, 43.90, 10.33, 44.02)
    bounds = web_bounds(*lonlat)
    area = BUILD / "apuane"
    buildings = read_shapes(area / "buildings.gpkg", lonlat)
    lines = (area / "built-areas.wkt").read_text().splitlines()
    built = geopandas.GeoSeries(
        [wkt.loads(line) for line in lines if line.strip()], crs="EPSG:4326"
    ).to_crs(WEB)

    fig, ax = plt.subplots(figsize=(10, 8))
    frame(ax, bounds)
    built.plot(ax=ax, color=BUILT_AREA, alpha=0.35, linewidth=0)
    buildings.plot(ax=ax, color=BUILDING, linewidth=0)
    ax.legend(
        handles=[
            Patch(color=BUILDING, label="edifici (OSM)"),
            Patch(
                color=BUILT_AREA,
                alpha=0.35,
                label='aree costruite: per la pipeline, qui è "in paese"',
            ),
        ],
        loc="lower left",
        fontsize=11,
        framealpha=0.9,
    )
    save(fig, "built-areas")


def hillshade_steps() -> None:
    lonlat = (7.15, 45.48, 7.45, 45.66)
    bounds = web_bounds(*lonlat)
    extent = (bounds[0], bounds[2], bounds[1], bounds[3])
    area = BUILD / "valle-d-aosta"
    dem = read_raster(area / "dem.tif", bounds, 1).astype(float)
    dem[dem < -1000] = numpy.nan
    shade = read_raster(area / "hillshade.tif", bounds, 1)
    shadows = numpy.moveaxis(
        read_raster(area / "hillshade-shadows.tif", bounds, [1, 2, 3, 4]), 0, -1
    )
    glaciers = read_shapes(area / "glaciers.gpkg", lonlat)

    fig, axes = plt.subplots(1, 3, figsize=(18, 7))
    titles = [
        "1. Terreno: la quota di ogni punto",
        "2. Ombreggiatura",
        "3. Sole ombre, sopra la mappa",
    ]
    for ax, title in zip(axes, titles, strict=True):
        frame(ax, bounds)
        ax.set_title(title, fontsize=14)
    axes[0].imshow(dem, cmap="gray", extent=extent)
    axes[1].imshow(shade, cmap="gray", extent=extent)
    glaciers.plot(ax=axes[2], color=GLACIER, linewidth=0)
    axes[2].imshow(shadows, extent=extent, zorder=10)
    save(fig, "hillshade-steps")


IMAGES = {"built-areas": built_areas, "hillshade-steps": hillshade_steps}


def main() -> None:
    names = sys.argv[1:] or list(IMAGES)
    for name in names:
        if name not in IMAGES:
            raise SystemExit(f"Immagine sconosciuta: {name}. Disponibili: {', '.join(IMAGES)}")
        IMAGES[name]()


if __name__ == "__main__":
    main()
