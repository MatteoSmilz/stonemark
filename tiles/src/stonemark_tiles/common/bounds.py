from dataclasses import dataclass


@dataclass(frozen=True)
class Bounds:
    west: float
    south: float
    east: float
    north: float

    @classmethod
    def parse(cls, text: str) -> "Bounds":
        parts = text.split(",")
        if len(parts) != 4:
            raise ValueError(f"servono 4 numeri separati da virgole, trovato: {text!r}")
        west, south, east, north = (float(p) for p in parts)
        if not -180 <= west < east <= 180:
            raise ValueError("longitudini non valide: serve -180 <= ovest < est <= 180")
        if not -90 <= south < north <= 90:
            raise ValueError("latitudini non valide: serve -90 <= sud < nord <= 90")
        return cls(west, south, east, north)

    def expanded(self, margin: float) -> "Bounds":
        return Bounds(
            self.west - margin,
            self.south - margin,
            self.east + margin,
            self.north + margin,
        )

    def __str__(self) -> str:
        return f"{self.west},{self.south},{self.east},{self.north}"
