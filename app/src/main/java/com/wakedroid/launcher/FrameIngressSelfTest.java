package com.wakedroid.launcher;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Sends one small WDRG test frame through the real JNI ingress.
 * This verifies the app-owned Surface -> FrameIngress -> FrameRenderer path;
 * it does not claim that Wine/X11 is producing game frames.
 */
final class FrameIngressSelfTest {
    private static final int WIDTH = 64;
    private static final int HEIGHT = 64;
    private static final int CHUNK_BYTES = 8192;

    private FrameIngressSelfTest() {}

    static boolean submitDiagnosticFrame() {
        final int payloadBytes = WIDTH * HEIGHT * 4;
        ByteBuffer frame = ByteBuffer.allocate(24 + payloadBytes).order(ByteOrder.LITTLE_ENDIAN);
        frame.put((byte) 'W').put((byte) 'D').put((byte) 'R').put((byte) 'G');
        frame.putInt(1);
        frame.putInt(WIDTH);
        frame.putInt(HEIGHT);
        frame.putInt(WIDTH * 4);
        frame.putInt(payloadBytes);

        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                boolean grid = (x % 8 == 0) || (y % 8 == 0);
                frame.put((byte) (grid ? 30 : 8));
                frame.put((byte) (grid ? 110 : 20));
                frame.put((byte) (grid ? 90 : 32));
                frame.put((byte) 255);
            }
        }

        byte[] packet = frame.array();
        for (int offset = 0; offset < packet.length; offset += CHUNK_BYTES) {
            int length = Math.min(CHUNK_BYTES, packet.length - offset);
            byte[] chunk = new byte[length];
            System.arraycopy(packet, offset, chunk, 0, length);
            if (!NativeBridge.submitFrameBytes(chunk)) return false;
        }
        return true;
    }
}
