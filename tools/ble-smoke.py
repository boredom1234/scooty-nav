"""Development-only BLE smoke test for the ScootyHUD firmware.

Connects from this laptop, writes real protocol frames and leaves the display in
a known state. Not part of the app; requires `pip install bleak`.
"""

import argparse
import asyncio
import struct

from bleak import BleakClient, BleakScanner

SERVICE_UUID = "6c8f0001-7a5b-4c3d-9e21-5b1f0a7d4e10"
NAV_CHARACTERISTIC_UUID = "6c8f0002-7a5b-4c3d-9e21-5b1f0a7d4e10"
DEVICE_NAME = "ScootyHUD"

FRAME_NAV_STATE = 0x01
FRAME_TRIP = 0x02
FRAME_ICON_CHUNK = 0x03
FRAME_CLEAR = 0x04
FRAME_HELLO = 0x05
FRAME_PING = 0x06

ICON_SIZE = 96
ICON_BYTES = ICON_SIZE * ICON_SIZE // 8
CHUNK_BYTES = 178


def hello(name: str) -> bytes:
    payload = name.encode("ascii")[:20]
    return bytes([FRAME_HELLO, 1, len(payload)]) + payload


def nav_state(street: str, distance_text: str, distance_m: int, icon_id: int, flags: int = 0x01) -> bytes:
    street_bytes = street.encode("ascii")[:60]
    text_bytes = distance_text.encode("ascii")[:10]
    return (
        bytes([FRAME_NAV_STATE, flags])
        + struct.pack("<I", distance_m)
        + bytes([icon_id, len(street_bytes)])
        + street_bytes
        + bytes([len(text_bytes)])
        + text_bytes
    )


def trip(minutes: int, meters: int, hour: int, minute: int) -> bytes:
    return (
        bytes([FRAME_TRIP])
        + struct.pack("<H", minutes)
        + struct.pack("<I", meters)
        + bytes([hour, minute])
    )


def clear() -> bytes:
    return bytes([FRAME_CLEAR])


def left_arrow_bits() -> bytes:
    bits = bytearray(ICON_BYTES)

    def light(x: int, y: int) -> None:
        index = y * ICON_SIZE + x
        bits[index // 8] |= 0x80 >> (index % 8)

    for y in range(40, 56):
        for x in range(16, 82):
            light(x, y)
    for x in range(8, 55):
        half = int((x - 8) * 0.55)
        for y in range(48 - half, 49 + half):
            if 0 <= y < ICON_SIZE:
                light(x, y)
    return bytes(bits)


def icon_chunks(icon_id: int, bits: bytes) -> list[bytes]:
    total = (len(bits) + CHUNK_BYTES - 1) // CHUNK_BYTES
    frames = []
    for index in range(total):
        payload = bits[index * CHUNK_BYTES : (index + 1) * CHUNK_BYTES]
        frames.append(bytes([FRAME_ICON_CHUNK, icon_id, index, total]) + payload)
    return frames


async def find_device(timeout: float):
    devices = await BleakScanner.discover(timeout=timeout, return_adv=True)
    for address, (device, advertisement) in devices.items():
        services = [str(uuid).lower() for uuid in (advertisement.service_uuids or [])]
        if SERVICE_UUID in services or DEVICE_NAME in (device.name or ""):
            return device
    return None


async def run(args: argparse.Namespace) -> int:
    print(f"scanning for {DEVICE_NAME} ({args.timeout}s)")
    device = await find_device(args.timeout)
    if device is None:
        print("device not found")
        return 1

    print(f"connecting to {device.name or 'unknown'} ({device.address})")
    async with BleakClient(device, timeout=20) as client:
        for frame in [hello("laptop")] + icon_chunks(0x2A, left_arrow_bits()):
            await client.write_gatt_char(NAV_CHARACTERISTIC_UUID, frame, response=False)
        await client.write_gatt_char(
            NAV_CHARACTERISTIC_UUID,
            nav_state("Outer Ring Rd", "300 m", 300, 0x2A),
            response=False,
        )
        await client.write_gatt_char(
            NAV_CHARACTERISTIC_UUID, trip(18, 6200, 14, 35), response=False
        )
        print("frames written, display should show the left arrow")

        if args.clear:
            await asyncio.sleep(args.hold)
            await client.write_gatt_char(NAV_CHARACTERISTIC_UUID, clear(), response=False)
            print("CLEAR sent")

    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Write ScootyHUD protocol frames over BLE")
    parser.add_argument("--timeout", type=float, default=15.0, help="scan timeout in seconds")
    parser.add_argument("--hold", type=float, default=10.0, help="seconds to keep the frame shown")
    parser.add_argument("--clear", action="store_true", help="send CLEAR after holding")
    return asyncio.run(run(parser.parse_args()))


if __name__ == "__main__":
    raise SystemExit(main())
