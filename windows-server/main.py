import tkinter as tk
import asyncio
import threading
import pyautogui
import logging
from ui import AppUI
from bluetooth_manager import BluetoothManager

logging.basicConfig(level=logging.INFO)

class MainApp:
    def __init__(self):
        self.root = tk.Tk()
        self.ui = AppUI(self.root, self.on_start_stop, self.on_key_remap)
        self.key_mapping = {
            "next": "right",
            "prev": "left"
        }
        
        self.loop = asyncio.new_event_loop()
        self.bt_manager = BluetoothManager(self.on_status_change, self.on_command_received)
        self.bt_thread = None

    def on_start_stop(self, is_running):
        if is_running:
            self.bt_thread = threading.Thread(target=self.run_asyncio_loop, daemon=True)
            self.bt_thread.start()
            asyncio.run_coroutine_threadsafe(self.bt_manager.start(), self.loop)
        else:
            asyncio.run_coroutine_threadsafe(self.bt_manager.stop(), self.loop)

    def run_asyncio_loop(self):
        asyncio.set_event_loop(self.loop)
        self.loop.run_forever()

    def on_key_remap(self, action, key):
        self.key_mapping[action] = key

    def on_status_change(self, text):
        # Update UI safely from asyncio thread
        self.root.after(0, self.ui.update_status, text)

    def on_command_received(self, command):
        logging.info(f"Command received: {command}")
        # Update UI safely
        self.root.after(0, self.ui.set_last_command, command)

        if command == "CMD_NEXT":
            pyautogui.press(self.key_mapping["next"])
        elif command == "CMD_PREV":
            pyautogui.press(self.key_mapping["prev"])

    def run(self):
        def on_closing():
            if self.ui.is_running:
                self.on_start_stop(False)
            self.root.destroy()
            
        self.root.protocol("WM_DELETE_WINDOW", on_closing)
        self.root.mainloop()

if __name__ == "__main__":
    app = MainApp()
    app.run()
