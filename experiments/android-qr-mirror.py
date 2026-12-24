"""Mirror the QR code shown by the Android probe on the PC screen (so the phone's Steam app can scan it)."""
import io
import os
import shutil
import subprocess
import sys
import tkinter as tk

from PIL import Image, ImageTk


def find_adb():
    """Use adb from ANDROID_HOME / ANDROID_SDK_ROOT or PATH."""
    for env in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        sdk = os.environ.get(env)
        if not sdk:
            continue
        exe = "adb.exe" if os.name == "nt" else "adb"
        candidate = os.path.join(sdk, "platform-tools", exe)
        if os.path.exists(candidate):
            return candidate
    return shutil.which("adb") or "adb"


ADB = find_adb()
# Optional: set ANDROID_SERIAL when more than one device is attached.
DEVICE = os.environ.get("ANDROID_SERIAL", "")
SERIAL_ARGS = ["-s", DEVICE] if DEVICE else []
# Region of the QR ImageView in the device screenshot (x1, y1, x2, y2).
QR_BOX = (56, 1231, 890, 2145)
SIZE = 520


def grab():
    raw = subprocess.run(
        [ADB, *SERIAL_ARGS, "exec-out", "screencap", "-p"],
        capture_output=True, check=False,
    ).stdout
    if not raw:
        return None
    img = Image.open(io.BytesIO(raw)).convert("RGB")
    if img.size != (1272, 2800):
        return None
    return img.crop(QR_BOX).resize((SIZE, SIZE), Image.NEAREST)


def tick(root, label, state):
    img = grab()
    if img is not None:
        state["photo"] = ImageTk.PhotoImage(img)
        label.configure(image=state["photo"])
    root.after(1500, lambda: tick(root, label, state))


def main():
    root = tk.Tk()
    root.title("Android QR mirror - scan with Steam Mobile App")
    root.attributes("-topmost", True)
    label = tk.Label(root, text="waiting for QR...", bg="white")
    label.pack()
    state = {}
    root.after(100, lambda: tick(root, label, state))
    root.mainloop()


if __name__ == "__main__":
    sys.exit(main())
