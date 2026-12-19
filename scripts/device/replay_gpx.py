import argparse
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime

MAX_POINTS_PER_SECOND = 5

SEA_LEVEL_HPA = 1013.25


def local(tag):
    return tag.rsplit("}", 1)[-1]


def read(path):
    points = []
    for element in ET.parse(path).getroot().iter():
        if local(element.tag) != "trkpt":
            continue
        ele = when = None
        for child in element:
            name = local(child.tag)
            if name == "ele" and child.text:
                ele = float(child.text)
            elif name == "time" and child.text:
                when = datetime.fromisoformat(child.text.strip()).timestamp()
        points.append((when, float(element.get("lat")), float(element.get("lon")), ele))
    return points


def schedule(points, interval):
    if all(when is not None for when, *_ in points):
        start = points[0][0]
        seconds, last = [], 0.0
        for when, *_ in points:
            last = max(last, when - start)
            seconds.append(last)
        return seconds
    return [i * interval for i in range(len(points))]


def pressure_at(ele):
    """La pressione dell'atmosfera standard a una quota, in hPa (la stessa formula del core)."""
    return SEA_LEVEL_HPA * (1 - ele / 44330) ** 5.255


def emulator(*command):
    result = subprocess.run(["adb", "emu", *command], check=False, capture_output=True, text=True)
    if result.returncode != 0 or "KO" in result.stdout:
        sys.exit(
            f"adb emu {' '.join(command)} non riuscito: "
            f"{result.stdout.strip()} {result.stderr.strip()}"
        )


def send(lat, lon, ele):
    command = ["geo", "fix", f"{lon:.7f}", f"{lat:.7f}"]
    if ele is not None:
        command.append(f"{ele:.1f}")
    emulator(*command)


def send_pressure(hpa):
    emulator("sensor", "set", "pressure", f"{hpa:.3f}")


def main():
    parser = argparse.ArgumentParser(description="Fa scorrere una traccia GPX sull'emulatore.")
    parser.add_argument("gpx")
    parser.add_argument("--speed", type=float, default=1.0, help="1 = tempo reale")
    parser.add_argument(
        "--interval", type=float, default=5.0, help="secondi tra i punti, se mancano gli orari"
    )
    parser.add_argument(
        "--from-minute", type=float, default=0.0, help="comincia da questo minuto della traccia"
    )
    parser.add_argument(
        "--pressure",
        action=argparse.BooleanOptionalAction,
        default=True,
        help="imposta anche il barometro, dalla quota del GPX",
    )
    parser.add_argument(
        "--weather", type=float, default=0.0, help="hPa in più dell'atmosfera standard"
    )
    parser.add_argument(
        "--drift", type=float, default=0.0, help="hPa all'ora, sul tempo reale del replay"
    )
    args = parser.parse_args()

    points = read(args.gpx)
    if not points:
        sys.exit("Nessun punto nella traccia")
    seconds = schedule(points, args.interval)
    timed = points[0][0] is not None
    total = seconds[-1]
    print(
        f"{len(points)} punti, {total / 60:.0f} minuti di traccia"
        f"{'' if timed else f' (orari inventati, uno ogni {args.interval:g} s)'}"
        f", a {args.speed:g}x: {total / 60 / args.speed:.0f} minuti"
    )
    if args.pressure:
        print(f"Barometro: atmosfera standard {args.weather:+g} hPa, deriva {args.drift:+g} hPa/h")

    skip_until = args.from_minute * 60
    started = time.monotonic()
    last_sent = -1.0
    sent = 0
    try:
        for (_, lat, lon, ele), second in zip(points, seconds):
            if second < skip_until:
                continue
            target = (second - skip_until) / args.speed
            if last_sent >= 0 and target - last_sent < 1 / MAX_POINTS_PER_SECOND:
                continue
            wait = started + target - time.monotonic()
            if wait > 0:
                time.sleep(wait)
            send(lat, lon, ele)
            if args.pressure and ele is not None:
                hours = (time.monotonic() - started) / 3600
                send_pressure(pressure_at(ele) + args.weather + args.drift * hours)
            last_sent = target
            sent += 1
            if sent % 50 == 0:
                print(
                    f"  minuto {second / 60:5.1f} di {total / 60:.0f}: "
                    f"{lat:.5f}, {lon:.5f}, {ele or 0:.0f} m"
                )
    except KeyboardInterrupt:
        print("\nInterrotto")
    print(f"Inviati {sent} punti")


if __name__ == "__main__":
    main()
