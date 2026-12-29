package com.example.roshdeandishe.school.internal;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

final class StoryVideo {
    private StoryVideo() {}

    // Check the MP4 container and a video handler without decoding untrusted media.
    static boolean valid(byte[] bytes) {
        if (bytes.length > 6 * 1024 * 1024) return false;
        ByteBuffer file = ByteBuffer.wrap(bytes);
        return file.remaining() >= 16 && file.getInt(4) == 0x66747970 // ftyp
                && contains(file, "mdat") && contains(file, "moov", "trak", "mdia", "hdlr");
    }

    private static boolean contains(ByteBuffer boxes, String... path) {
        ByteBuffer cursor = boxes.duplicate();
        while (cursor.remaining() >= 8) {
            int start = cursor.position();
            long size = Integer.toUnsignedLong(cursor.getInt());
            String type = new String(cursor.array(), cursor.arrayOffset() + start + 4, 4, StandardCharsets.US_ASCII);
            cursor.getInt();
            if (size == 1) {
                if (cursor.remaining() < 8) return false;
                size = cursor.getLong();
            } else if (size == 0) {
                size = cursor.limit() - start;
            }
            if (size < cursor.position() - start || size > cursor.limit() - start) return false;
            int end = start + (int) size;
            if (type.equals(path[0])) {
                ByteBuffer payload = cursor.slice(cursor.position(), end - cursor.position());
                if (path.length == 1) {
                    if (type.equals("mdat") ? payload.hasRemaining()
                            : payload.remaining() >= 12 && payload.getInt(8) == 0x76696465) return true; // vide
                } else if (contains(payload, java.util.Arrays.copyOfRange(path, 1, path.length))) {
                    return true;
                }
            }
            cursor.position(end);
        }
        return false;
    }
}
