from datetime import datetime


def step(message: str) -> None:
    print(f"{datetime.now():%H:%M:%S} {message}", flush=True)
