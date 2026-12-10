# Create virtual environment if it doesn't exist
if (-Not (Test-Path "venv")) {
    python -m venv venv
}

# Activate virtual environment
.\venv\Scripts\activate

# Install requirements including pyinstaller
pip install -r requirements.txt
pip install pyinstaller

# Build the executable (--onedir + --noupx reduces false-positive antivirus/browser flags)
pyinstaller --noconfirm --onedir --noupx --windowed --name "ppt_remote" --hidden-import bleak --hidden-import bleak.backends.winrt.client --hidden-import bleak.backends.winrt.scanner --clean main.py

Write-Host "Build complete. Executable is located in dist/ppt_remote/"

# Build Inno Setup installer if ISCC.exe is installed
$iscc = "C:\Program Files (x86)\Inno Setup 6\ISCC.exe"
if (Test-Path $iscc) {
    & $iscc "installer.iss"
    Write-Host "Installer complete. Output is located in Output/"
} else {
    Write-Host "Inno Setup 6 not found at '$iscc'. Skipping installer creation."
}
