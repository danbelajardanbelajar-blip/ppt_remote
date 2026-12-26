import asyncio
import logging
import threading
import tkinter as tk
import pyautogui
from ui import AppUI
from bluetooth_manager import BluetoothManager

logging.basicConfig(level=logging.INFO)
pyautogui.FAILSAFE = False


class MainApp:
    def __init__(self):
        self.is_closing = False
        self.root = tk.Tk()
        self.ui = AppUI(self.root, self.on_start_stop, self.on_key_remap)
        self.key_mapping = {
            "next": "right",
            "prev": "left"
        }

        self.loop = asyncio.new_event_loop()
        self.bt_manager = BluetoothManager(self.on_status_change, self.on_command_received)
        self.bt_thread = threading.Thread(target=self.run_asyncio_loop, daemon=True)
        self.bt_thread.start()

    def on_start_stop(self, is_running):
        if is_running:
            asyncio.run_coroutine_threadsafe(self.bt_manager.start(), self.loop)
        else:
            asyncio.run_coroutine_threadsafe(self.bt_manager.stop(), self.loop)

    def run_asyncio_loop(self):
        asyncio.set_event_loop(self.loop)
        self.loop.run_forever()

    def on_key_remap(self, action, key):
        self.key_mapping[action] = key

    def on_status_change(self, text):
        if self.is_closing:
            return
        # Update UI safely from asyncio thread
        self.root.after(0, self.ui.update_status, text)

    def on_command_received(self, command):
        if self.is_closing:
            return
        logging.info(f"Command received: {command}")
        self.root.after(0, self._handle_command_on_ui_thread, command)

    def _handle_command_on_ui_thread(self, command):
        self.ui.set_last_command(command)
        try:
            if command == "CMD_NEXT":
                pyautogui.press(self.key_mapping["next"])
            elif command == "CMD_PREV":
                pyautogui.press(self.key_mapping["prev"])
        except Exception as e:
            logging.error(f"Key press error: {e}")

    def run(self):
        def on_closing():
            self.is_closing = True
            if self.ui.is_running:
                # Let the phone be disconnected cleanly before the loop goes away
                stopping = asyncio.run_coroutine_threadsafe(self.bt_manager.stop(), self.loop)
                try:
                    stopping.result(timeout=3)
                except Exception as e:
                    logging.warning(f"Bluetooth did not stop cleanly: {e!r}")
            self.loop.call_soon_threadsafe(self.loop.stop)
            self.root.destroy()

        self.root.protocol("WM_DELETE_WINDOW", on_closing)
        self.root.mainloop()


if __name__ == "__main__":
    app = MainApp()
    app.run()
