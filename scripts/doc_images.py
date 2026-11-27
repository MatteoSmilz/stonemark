import sys
from pathlib import Path

import contextily
import geopandas
import matplotlib.pyplot as plt
import numpy
import rasterio
from pyproj import Transformer
from rasterio.enums import Resampling
from rasterio.vrt import WarpedVRT
from rasterio.windows import from_bounds
from shapely import wkt

contextily.tile.USER_AGENT = "Stonemark-docs/1.0 (+https://github.com/matteosmilz/stonemark)"

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "tiles" / "build"
OUTPUT = ROOT / "docs" / "map" / "img"
WEB = "EPSG:3857"
TO_WEB = Transformer.from_crs("EPSG:4326", WEB, always_xy=True)
BASEMAP = contextily.providers.CartoDB.Positron
BUILT_AREA_COLOR = "#e8590c"


def web_bounds(west: float, south: float, east: float, north: float) -> tuple[float, float, float, float]:
    x0, y0 = TO_WEB.transform(west, south)
    x1, y1 = TO_WEB.transform(east, north)
    return x0, y0, x1, y1


def read(path: Path, bounds: tuple, bands) -> numpy.ndarray:
    with rasterio.open(path) as source, WarpedVRT(source, crs=WEB, resampling=Resampling.bilinear) as vrt:
        window = from_bounds(*bounds, transform=vrt.transform)
        return vrt.read(bands, window=window)


def frame(ax, bounds: tuple) -> None:
    ax.set_xlim(bounds[0], bounds[2])
    ax.set_ylim(bounds[1], bounds[3])
    ax.set_axis_off()


def save(fig, name: str) -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    path = OUTPUT / f"{name}.webp"
    fig.savefig(path, dpi=110, bbox_inches="tight", pad_inches=0.05, pil_kwargs={"quality": 85})
    plt.close(fig)
    print(f"Salvata {path.relative_to(ROOT)}")


def built_areas() -> None:
    bounds = web_bounds(10.15, 43.90, 10.33, 44.02)
    lines = (BUILD / "apuane" / "built-areas.wkt").read_text().splitlines()
    areas = geopandas.GeoSeries([wkt.loads(line) for line in lines if line.strip()], crs="EPSG:4326").to_crs(WEB)
    fig, ax = plt.subplots(figsize=(10, 8))
    frame(ax, bounds)
    contextily.add_basemap(ax, crs=WEB, source=BASEMAP, attribution_size=7)
    areas.plot(ax=ax, color=BUILT_AREA_COLOR, edgecolor=BUILT_AREA_COLOR, alpha=0.5, linewidth=0.5, zorder=10)
    save(fig, "built-areas")


def hillshade_steps() -> None:
    bounds = web_bounds(7.15, 45.48, 7.45, 45.66)
    extent = (bounds[0], bounds[2], bounds[1], bounds[3])
    area = BUILD / "valle-d-aosta"
    dem = read(area / "dem.tif", bounds, 1).astype(float)
    dem[dem < -1000] = numpy.nan
    shade = read(area / "hillshade.tif", bounds, 1)
    shadows = numpy.moveaxis(read(area / "hillshade-shadows.tif", bounds, [1, 2, 3, 4]), 0, -1)

    fig, axes = plt.subplots(1, 3, figsize=(18, 7))
    panels = [
        ("Terreno: la quota di ogni punto", dem),
        ("Ombreggiatura", shade),
        ("Sole ombre, sopra la mappa", None),
    ]
    for ax, (title, image) in zip(axes, panels, strict=True):
        frame(ax, bounds)
        ax.set_title(title, fontsize=14)
        if image is not None:
            ax.imshow(image, cmap="gray", extent=extent)
    contextily.add_basemap(axes[2], crs=WEB, source=BASEMAP, attribution_size=7)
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