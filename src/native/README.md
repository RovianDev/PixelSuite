# psavb

`res/raw/psavb.bin` is `psavb.c` built as a static arm64 program:

    zig cc -target aarch64-linux-musl -static -O2 -s -o psavb.bin psavb.c

It checks that an init_boot image is the original one the phone's verified boot vouches for, for Keep root through
system updates.
