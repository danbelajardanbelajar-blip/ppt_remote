import asyncio
import logging
import time
from bleak import BleakScanner, BleakClient

# We will look for this Service UUID advertised by the Android app
SERVICE_UUID = "0000ffe0-0000-1000-8000-00805f9b34fb"
CHARACTERISTIC_UUID = "0000ffe1-0000-1000-8000-00805f9b34fb"

# The Android app answers every read of the characteristic with this value. The
# UUIDs above are shared with common BLE modules (e.g. HM-10), so it is what
# tells a phone running PPT Remote apart from them.
IDENTITY_RESPONSE = b"OK"
IGNORE_FOREIGN_DEVICE_SECONDS = 60


class BluetoothManager:
    def __init__(self, on_status_change, on_command_received):
        self.on_status_change = on_status_change
        self.on_command_received = on_command_received
        self._task = None
        self._lock = asyncio.Lock()
        self._reset_device_memory()

    def _reset_device_memory(self):
        self._last_name = None  # Phone to prefer when reconnecting
        self._failed = set()  # Addresses to try last
        self._ignored_until = {}  # Addresses that are not PPT Remote

    async def start(self):
        async with self._lock:
            if self._task and not self._task.done():
                return
            self._reset_device_memory()
            self._task = asyncio.create_task(self._run())

    async def stop(self):
        # The lock makes a following start() wait until this session is fully
        # gone, so two sessions can never deliver the same command twice.
        async with self._lock:
            if self._task:
                self._task.cancel()
                await asyncio.gather(self._task, return_exceptions=True)
                self._task = None
            self.on_status_change("Status: Disconnected")

    async def _run(self):
        while True:
            try:
                self.on_status_change("Status: Scanning...")
                logging.info("Scanning for PPT Remote...")
                device = await self._find_device()
                if device is None:
                    await asyncio.sleep(1.5)
                    continue
                await self._run_session(device)
            except Exception as e:
                self._report_error(e)
                await asyncio.sleep(3)

    async def _find_device(self):
        devices = await BleakScanner.discover(timeout=5.0, return_adv=True)
        now = time.monotonic()
        candidates = []
        for device, adv in devices.values():
            uuids = [u.lower() for u in (adv.service_uuids or [])]
            if "PPT Remote" not in (device.name, adv.local_name) and SERVICE_UUID not in uuids:
                continue
            if self._ignored_until.get(device.address, 0) > now:
                continue
            candidates.append((device, adv))
        if not candidates:
            return None

        def priority(candidate):
            device, adv = candidate
            return (
                device.address not in self._failed,
                self._last_name is not None and device.name == self._last_name,
                adv.rssi,
            )

        # Previously connected phone first, otherwise the closest one
        return max(candidates, key=priority)[0]

    async def _run_session(self, device):
        label = device.name or device.address
        self.on_status_change(f"Status: Connecting to {label}...")
        logging.info(f"Connecting to {device.address}...")

        disconnected = asyncio.Event()

        def on_disconnect(_client):
            logging.warning("BLE client disconnected callback triggered")
            disconnected.set()

        def on_notification(_sender, data):
            self.on_command_received(data.decode("utf-8", errors="replace").strip())

        # Cleared again below once the device has proven to work
        self._failed.add(device.address)
        async with BleakClient(device, disconnected_callback=on_disconnect, timeout=10.0) as client:
            identity = await client.read_gatt_char(CHARACTERISTIC_UUID)
            if bytes(identity) != IDENTITY_RESPONSE:
                logging.warning(f"{device.address} is not PPT Remote, ignoring it")
                self._ignored_until[device.address] = time.monotonic() + IGNORE_FOREIGN_DEVICE_SECONDS
                return

            await client.start_notify(CHARACTERISTIC_UUID, on_notification)
            self._failed.discard(device.address)
            self._last_name = device.name
            self.on_status_change(f"Status: Connected to {label}")
            logging.info(f"Connected to {label}")

            while client.is_connected and not disconnected.is_set():
                try:
                    await asyncio.wait_for(disconnected.wait(), timeout=15)
                except asyncio.TimeoutError:
                    # GATT keepalive to detect silent/half-open drops when phone locks
                    await client.read_gatt_char(CHARACTERISTIC_UUID)

        self.on_status_change("Status: Disconnected (Reconnecting...)")

    def _report_error(self, error):
        msg = str(error)
        logging.error(f"Bluetooth Error: {msg}")
        lower = msg.lower()
        if (
            "not ready" in lower
            or "not available" in lower
            or "radio" in lower
            or "turned off" in lower
            or "winerror -2147020577" in lower
        ):
            self.on_status_change("Status: Bluetooth PC Mati! Nyalakan Bluetooth")
        else:
            self.on_status_change(f"Error: {msg}")
