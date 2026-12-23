package be.assistent.app;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;

final class Wav {
    static final int HZ = 16000;
    private Wav() {}

    static byte[] maak(List<short[]> stukken) {
        int n = 0;
        for (short[] s : stukken) n += s.length;
        ByteBuffer b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + n * 2).put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII))
                .putInt(16).putShort((short) 1).putShort((short) 1).putInt(HZ).putInt(HZ * 2).putShort((short) 2).putShort((short) 16)
                .put("data".getBytes(StandardCharsets.US_ASCII)).putInt(n * 2);
        for (short[] s : stukken) for (short x : s) b.putShort(x);
        return b.array();
    }
}
