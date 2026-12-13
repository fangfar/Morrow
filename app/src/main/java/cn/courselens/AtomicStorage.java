package cn.courselens;

import android.util.AtomicFile;
import java.io.*;

/** Callers serialize access, including reads that can restore a legacy .bak. */
final class AtomicStorage {
    private AtomicStorage() {}

    private static File backup(AtomicFile file) {
        return new File(file.getBaseFile() + ".bak");
    }

    static boolean exists(AtomicFile file) {
        return file.getBaseFile().exists() || backup(file).exists();
    }

    static byte[] read(AtomicFile file, int limit) throws IOException {
        if (backup(file).length() > limit) throw new IOException("本机备份文件过大");
        try (FileInputStream in = file.openRead()) {
            if (backup(file).exists()) throw new IOException("无法恢复上次写入的文件");
            long size = in.getChannel().size();
            if (size > limit) throw new IOException("本机文件过大");
            byte[] bytes = new byte[(int) size];
            new DataInputStream(in).readFully(bytes);
            if (in.read() != -1) throw new IOException("读取期间文件已更改");
            return bytes;
        }
    }

    static void write(AtomicFile file, byte[] bytes) throws IOException {
        FileOutputStream out = file.startWrite();
        try {
            out.write(bytes);
            // AtomicFile can log sync or rename failures without throwing.
            out.getFD().sync();
            file.finishWrite(out);
        } catch (IOException | RuntimeException error) {
            file.failWrite(out);
            throw error;
        }
        try (FileInputStream in = file.openRead()) {
            if (in.getChannel().size() != bytes.length || backup(file).exists())
                throw new IOException("文件写入校验失败");
            byte[] buffer = new byte[Math.min(8192, bytes.length)];
            DataInputStream data = new DataInputStream(in);
            for (int offset = 0; offset < bytes.length; offset += buffer.length) {
                int count = Math.min(buffer.length, bytes.length - offset);
                data.readFully(buffer, 0, count);
                for (int i = 0; i < count; i++)
                    if (buffer[i] != bytes[offset + i]) throw new IOException("文件写入校验失败");
            }
        }
    }
}
