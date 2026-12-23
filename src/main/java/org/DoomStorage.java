package org;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.Locale;

/** Persistent host-backed savegame and config storage for bare-metal Doom newlib syscalls. */
final class DoomStorage implements AutoCloseable {
  static final int FIRST_FD = 10;
  static final int MAX_FILES = 8;
  static final int PASSTHROUGH = -2;
  static final int ENOENT = 2, EBADF = 9, EINVAL = 22, EMFILE = 24;
  private static final int O_ACCMODE = 3, O_WRONLY = 1, O_RDWR = 2, O_APPEND = 8,
      O_CREAT = 0x200, O_TRUNC = 0x400;

  private final Path root;
  final FileChannel[] open = new FileChannel[MAX_FILES];
  private final boolean[] append = new boolean[MAX_FILES];
  int lastErrno;

  DoomStorage(Path root) {
    this.root = root;
  }

  static Path defaultRoot() {
    return Path.of(System.getProperty("user.home"), ".coreriscforge", "doom-saves");
  }

  private Path resolve(String guestPath) {
    int slash = Math.max(guestPath.lastIndexOf('/'), guestPath.lastIndexOf('\\'));
    String name = slash >= 0 ? guestPath.substring(slash + 1) : guestPath;
    if (name.isEmpty() || ".".equals(name) || "..".equals(name)) return null;
    if (name.toLowerCase(Locale.ROOT).equals("doom2.wad")) return null;
    return root.resolve(name);
  }

  int open(String guestPath, int flags) {
    Path file = resolve(guestPath);
    if (file == null) return PASSTHROUGH;
    int slot = -1;
    for (int i = 0; i < MAX_FILES; i++)
      if (open[i] == null) {
        slot = i;
        break;
      }
    if (slot < 0) {
      lastErrno = EMFILE;
      return -1;
    }
    int mode = flags & O_ACCMODE;
    boolean write = mode == O_WRONLY || mode == O_RDWR;
    boolean read = mode != O_WRONLY;
    boolean create = (flags & O_CREAT) != 0;
    boolean trunc = (flags & O_TRUNC) != 0;
    try {
      if (create) Files.createDirectories(root);
      else if (!Files.isRegularFile(file)) {
        lastErrno = ENOENT;
        return -1;
      }
      var opts = new java.util.HashSet<OpenOption>();
      if (read) opts.add(StandardOpenOption.READ);
      if (write) opts.add(StandardOpenOption.WRITE);
      if (create) opts.add(StandardOpenOption.CREATE);
      if (trunc && write) opts.add(StandardOpenOption.TRUNCATE_EXISTING);
      open[slot] = FileChannel.open(file, opts);
      append[slot] = (flags & O_APPEND) != 0;
      return FIRST_FD + slot;
    } catch (IOException e) {
      lastErrno = ENOENT;
      return -1;
    }
  }

  private int slot(int fd) {
    int idx = fd - FIRST_FD;
    return idx >= 0 && idx < MAX_FILES && open[idx] != null ? idx : -1;
  }

  int close(int fd) {
    int idx = slot(fd);
    if (idx < 0) return PASSTHROUGH;
    DoomAudio.tryQuietly(() -> open[idx].close());
    open[idx] = null;
    append[idx] = false;
    return 0;
  }

  int read(int fd, byte[] dst, int len) {
    int idx = slot(fd);
    if (idx < 0) return PASSTHROUGH;
    try {
      int n = open[idx].read(ByteBuffer.wrap(dst, 0, len));
      return Math.max(0, n);
    } catch (IOException e) {
      lastErrno = EBADF;
      return -1;
    }
  }

  int write(int fd, byte[] src, int len) {
    int idx = slot(fd);
    if (idx < 0) return PASSTHROUGH;
    try {
      FileChannel ch = open[idx];
      if (append[idx]) ch.position(ch.size());
      ByteBuffer buf = ByteBuffer.wrap(src, 0, len);
      while (buf.hasRemaining()) ch.write(buf);
      return len;
    } catch (IOException e) {
      lastErrno = EBADF;
      return -1;
    }
  }

  long lseek(int fd, long offset, int origin) {
    int idx = slot(fd);
    if (idx < 0) return PASSTHROUGH;
    try {
      FileChannel ch = open[idx];
      long base = switch (origin) {
        case 0 -> 0;
        case 1 -> ch.position();
        case 2 -> ch.size();
        default -> -1;
      };
      long next = base < 0 ? -1 : base + offset;
      if (base < 0 || next < 0) {
        lastErrno = EINVAL;
        return -1;
      }
      ch.position(next);
      return next;
    } catch (IOException e) {
      lastErrno = EINVAL;
      return -1;
    }
  }

  long size(int fd) {
    int idx = slot(fd);
    if (idx < 0) return PASSTHROUGH;
    try {
      return open[idx].size();
    } catch (IOException e) {
      lastErrno = EBADF;
      return -1;
    }
  }

  int unlink(String guestPath) {
    Path file = resolve(guestPath);
    if (file == null) {
      lastErrno = ENOENT;
      return -1;
    }
    try {
      if (Files.deleteIfExists(file)) return 0;
      lastErrno = ENOENT;
      return -1;
    } catch (IOException e) {
      lastErrno = ENOENT;
      return -1;
    }
  }

  int link(String oldGuest, String newGuest) {
    Path src = resolve(oldGuest), dst = resolve(newGuest);
    if (src == null || dst == null || !Files.isRegularFile(src)) {
      lastErrno = ENOENT;
      return -1;
    }
    try {
      Files.createDirectories(root);
      Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
      return 0;
    } catch (IOException e) {
      lastErrno = ENOENT;
      return -1;
    }
  }

  @Override
  public void close() {
    for (int i = 0; i < MAX_FILES; i++) close(FIRST_FD + i);
  }
}
