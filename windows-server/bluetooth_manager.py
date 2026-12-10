import asyncio
import logging
from bleak import BleakScanner, BleakClient

# We will look for this Service UUID advertised by the Android app
SERVICE_UUID = "0000ffe0-0000-1000-8000-00805f9b34fb"
CHARACTERISTIC_UUID = "0000ffe1-0000-1000-8000-00805f9b34fb"


class BluetoothManager:
    def __init__(self, on_status_change, on_command_received):
        self.on_status_change = on_status_change
        self.on_command_received = on_command_received
        self.client = None
        self.is_running = False

    async def start(self):
        if self.is_running:
            return
        self.is_running = True
        while self.is_running:
            try:
                self.on_status_change("Status: Scanning...")
                logging.info("Scanning for PPT Remote...")

                devices_dict = await BleakScanner.discover(timeout=5.0, return_adv=True)
                target_device = None
                for address, (d, adv) in devices_dict.items():
                    adv_uuids = [u.lower() for u in (adv.service_uuids or [])]
                    if (
                        d.name == "PPT Remote"
                        or adv.local_name == "PPT Remote"
                        or SERVICE_UUID.lower() in adv_uuids
                    ):
                        target_device = d
                        break

                if not target_device:
                    await asyncio.sleep(1.5)
                    continue

                device_label = target_device.name or target_device.address
                self.on_status_change(f"Status: Connecting to {device_label}...")
                logging.info(f"Connecting to {target_device.address}...")

                disconnected_event = asyncio.Event()

                def on_disconnect(_client):
                    logging.warning("BLE client disconnected callback triggered")
                    disconnected_event.set()

                async with BleakClient(
                    target_device, disconnected_callback=on_disconnect, timeout=10.0
                ) as client:
                    self.client = client
                    self.on_status_change(f"Status: Connected to {device_label}")
                    logging.info(f"Connected to {device_label}")

                    def notification_handler(_sender, data):
                        command = data.decode("utf-8").strip()
                        self.on_command_received(command)

                    await client.start_notify(CHARACTERISTIC_UUID, notification_handler)

                    idle_seconds = 0
                    while self.is_running and client.is_connected and not disconnected_event.is_set():
                        await asyncio.sleep(1)
                        idle_seconds += 1
                        # Periodic GATT keepalive to detect silent/half-open drops when phone locks
                        if idle_seconds >= 15:
                            idle_seconds = 0
                            await client.read_gatt_char(CHARACTERISTIC_UUID)

                    if client.is_connected:
                        try:
                            await client.stop_notify(CHARACTERISTIC_UUID)
                        except Exception:
                            pass
                    self.client = None
                    if self.is_running:
                        self.on_status_change("Status: Disconnected (Reconnecting...)")
            except Exception as e:
                self.client = None
                msg = str(e)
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
                await asyncio.sleep(3)

    async def stop(self):
        self.is_running = False
        if self.client and self.client.is_connected:
            try:
                await self.client.disconnect()
            except Exception:
                pass
        self.client = None
