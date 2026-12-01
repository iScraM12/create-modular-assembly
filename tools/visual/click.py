# Create: Modular Assembly - clicks into the virtual display (X server :99) for visual checks.
# Written with the help of Claude, an AI assistant by Anthropic.
# Usage: python3 tools/visual/click.py [button (1 left, 3 right)] [x y]; the first click into the game grabs the mouse.
import ctypes, sys, time
x11 = ctypes.cdll.LoadLibrary('libX11.so.6'); xtst = ctypes.cdll.LoadLibrary('libXtst.so.6')
x11.XOpenDisplay.restype = ctypes.c_void_p
d = ctypes.c_void_p(x11.XOpenDisplay(b':99'))
button = int(sys.argv[1]) if len(sys.argv) > 1 else 3
x, y = (int(sys.argv[2]), int(sys.argv[3])) if len(sys.argv) > 3 else (640, 360)
xtst.XTestFakeMotionEvent(d, 0, x, y, 0); x11.XFlush(d); time.sleep(0.2)
xtst.XTestFakeButtonEvent(d, button, True, 0); x11.XFlush(d); time.sleep(0.15)
xtst.XTestFakeButtonEvent(d, button, False, 0); x11.XFlush(d)
