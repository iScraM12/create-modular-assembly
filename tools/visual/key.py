# Create: Modular Assembly - presses one key in the virtual display (X server :99) for visual checks.
# Written with the help of Claude, an AI assistant by Anthropic.
# Usage: python3 tools/visual/key.py <X keycode> (9 is Escape).
import ctypes, sys, time
x11 = ctypes.cdll.LoadLibrary('libX11.so.6'); xtst = ctypes.cdll.LoadLibrary('libXtst.so.6')
x11.XOpenDisplay.restype = ctypes.c_void_p
d = ctypes.c_void_p(x11.XOpenDisplay(b':99'))
code = int(sys.argv[1])
xtst.XTestFakeKeyEvent(d, code, True, 0); x11.XFlush(d); time.sleep(0.1)
xtst.XTestFakeKeyEvent(d, code, False, 0); x11.XFlush(d)
