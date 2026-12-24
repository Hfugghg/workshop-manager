"""Always-on-top live QR viewer for the JavaSteam probe.

Polls qr_url.txt (written by probe.JavaSteamProbe whenever Steam rotates the QR challenge URL)
and re-renders the QR code in the window, so the code on screen never goes stale.

Usage: python qr_viewer.py [path-to-qr_url.txt]
"""
import sys
import time
import tkinter as tk
from pathlib import Path

import qrcode
from PIL import ImageTk

url_file = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).with_name("qr_url.txt")

root = tk.Tk()
root.title("Workshop Manager - Steam QR login")
root.configure(bg="white")
root.attributes("-topmost", True)

label_img = tk.Label(root, bg="white")
label_img.pack(padx=16, pady=16)
label_url = tk.Label(root, bg="white", fg="#333", font=("Consolas", 9))
label_url.pack(pady=(0, 12))

state = {"url": None, "img": None}


def tick():
    try:
        url = url_file.read_text(encoding="utf-8").strip()
    except Exception:
        url = ""
    if url and url != state["url"]:
        img = qrcode.make(url, border=3, box_size=9)
        photo = ImageTk.PhotoImage(img)
        state["img"] = photo
        state["url"] = url
        label_img.configure(image=photo)
        label_url.configure(text=url)
        root.title("Steam QR - updated " + time.strftime("%H:%M:%S"))
    root.after(300, tick)


tick()
root.mainloop()
