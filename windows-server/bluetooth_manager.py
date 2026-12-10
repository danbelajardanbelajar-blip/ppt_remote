import asyncio
from bleak import BleakScanner, BleakClient
import logging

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
        self.is_running = True
        while self.is_running:
            try:
                self.on_status_change("Status: Scanning...")
                logging.info("Scanning for PPT Remote...")
                
                devices_dict = await BleakScanner.discover(timeout=5.0, return_adv=True)
                target_device = None
                for address, (d, adv) in devices_dict.items():
                    if d.name == "PPT Remote" or adv.local_name == "PPT Remote" or SERVICE_UUID.lower() in [u.lower() for u in adv.service_uuids]:
                        target_device = d
                        break
                
                if not target_device:
                    await asyncio.sleep(2)
                    continue

                self.on_status_change(f"Status: Connecting to {target_device.name}...")
                logging.info(f"Connecting to {target_device.address}...")
                
                # Pass the BLEDevice object directly to BleakClient
                async with BleakClient(target_device) as client:
                    self.client = client
                    self.on_status_change(f"Status: Connected to {target_device.name}")
                    logging.info(f"Connected to {target_device.name}")
                    
                    def notification_handler(sender, data):
                        command = data.decode("utf-8").strip()
                        self.on_command_received(command)

                    await client.start_notify(CHARACTERISTIC_UUID, notification_handler)
                    
                    while self.is_running and client.is_connected:
                        await asyncio.sleep(1)
                        
                    if client.is_connected:
                        await client.stop_notify(CHARACTERISTIC_UUID)
                    self.client = None
                    self.on_status_change("Status: Disconnected")
            except Exception as e:
                logging.error(f"Bluetooth Error: {e}")
                import traceback
                traceback.print_exc()
                self.on_status_change(f"Error: {e}")
                await asyncio.sleep(3)

    async def stop(self):
        self.is_running = False
        if self.client and self.client.is_connected:
            await self.client.disconnect()
