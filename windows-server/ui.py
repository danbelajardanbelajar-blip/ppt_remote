import tkinter as tk
from tkinter import ttk

class AppUI:
    def __init__(self, root, on_start_stop, on_key_remap):
        self.root = root
        self.root.title("PPT Remote Server")
        self.root.geometry("450x400")
        
        # Modern Dark Theme Colors (Catppuccin Macchiato inspired)
        self.bg_color = "#1E1E2E"
        self.fg_color = "#CDD6F4"
        self.accent_color = "#89B4FA"
        self.card_color = "#313244"
        self.btn_bg = "#89B4FA"
        self.btn_fg = "#11111B"
        self.btn_hover = "#B4BEFE"
        self.btn_stop = "#F38BA8"
        
        self.root.configure(bg=self.bg_color)
        
        font_main = ("Segoe UI", 11)
        font_title = ("Segoe UI", 18, "bold")
        font_mono = ("Consolas", 11)

        # Style Configuration for Combobox
        style = ttk.Style()
        style.theme_use('default')
        style.configure("TCombobox", fieldbackground=self.card_color, background=self.card_color, foreground=self.fg_color, borderwidth=0, arrowcolor=self.accent_color)
        style.map("TCombobox", fieldbackground=[("readonly", self.card_color)], selectbackground=[("readonly", self.accent_color)])
        
        # Header Frame
        header = tk.Frame(root, bg=self.bg_color)
        header.pack(pady=(25, 5))
        
        self.status_var = tk.StringVar(value="Status: Disconnected")
        self.status_label = tk.Label(header, textvariable=self.status_var, font=font_title, bg=self.bg_color, fg=self.accent_color)
        self.status_label.pack()

        # Last Command Label
        self.last_command_label = tk.Label(root, text="Waiting for commands...", font=font_mono, bg=self.bg_color, fg="#A6ADC8")
        self.last_command_label.pack(pady=(0, 20))
        
        # Start/Stop Button
        self.is_running = False
        self.on_start_stop = on_start_stop
        
        self.start_stop_btn = tk.Button(
            root, text="Start Listening", command=self.toggle_running,
            font=("Segoe UI", 13, "bold"), bg=self.btn_bg, fg=self.btn_fg,
            activebackground=self.btn_hover, activeforeground=self.btn_fg,
            relief="flat", borderwidth=0, padx=25, pady=10, cursor="hand2"
        )
        self.start_stop_btn.pack(pady=10)
        
        # Keystroke configuration (Card)
        card = tk.Frame(root, bg=self.card_color, padx=20, pady=20)
        card.pack(pady=20, padx=30, fill="x")
        
        tk.Label(card, text="Key Mapping", font=("Segoe UI", 12, "bold"), bg=self.card_color, fg=self.accent_color).grid(row=0, column=0, columnspan=2, pady=(0, 15), sticky="w")
        
        keys = ["right", "left", "up", "down", "space", "enter", "pageup", "pagedown"]
        
        tk.Label(card, text="Next Slide (Vol Up):", font=font_main, bg=self.card_color, fg=self.fg_color).grid(row=1, column=0, pady=10, sticky="w")
        self.next_key_var = tk.StringVar(value="right")
        self.next_key_combo = ttk.Combobox(card, textvariable=self.next_key_var, values=keys, state="readonly", font=font_main, width=12)
        self.next_key_combo.grid(row=1, column=1, padx=10, pady=10, sticky="e")
        self.next_key_combo.bind("<<ComboboxSelected>>", lambda e: on_key_remap("next", self.next_key_var.get()))
        
        tk.Label(card, text="Prev Slide (Vol Down):", font=font_main, bg=self.card_color, fg=self.fg_color).grid(row=2, column=0, pady=10, sticky="w")
        self.prev_key_var = tk.StringVar(value="left")
        self.prev_key_combo = ttk.Combobox(card, textvariable=self.prev_key_var, values=keys, state="readonly", font=font_main, width=12)
        self.prev_key_combo.grid(row=2, column=1, padx=10, pady=10, sticky="e")
        self.prev_key_combo.bind("<<ComboboxSelected>>", lambda e: on_key_remap("prev", self.prev_key_var.get()))

        card.columnconfigure(0, weight=1)

    def toggle_running(self):
        self.is_running = not self.is_running
        if self.is_running:
            self.start_stop_btn.config(text="Stop Listening", bg=self.btn_stop, activebackground="#F9E2AF")
            self.on_start_stop(True)
        else:
            self.start_stop_btn.config(text="Start Listening", bg=self.btn_bg, activebackground=self.btn_hover)
            self.on_start_stop(False)
            self.update_status("Status: Disconnected")

    def update_status(self, text):
        self.status_var.set(text)
        if "Connected" in text:
            self.status_label.config(fg="#A6E3A1")
        elif "Error" in text or "Mati" in text:
            self.status_label.config(fg="#F38BA8")
        elif "Scanning" in text or "Connecting" in text:
            self.status_label.config(fg="#F9E2AF")
        else:
            self.status_label.config(fg=self.accent_color)

    def set_last_command(self, text):
        self.last_command_label.config(text=f"Last Command: {text}", fg="#F9E2AF")
