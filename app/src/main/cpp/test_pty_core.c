#define _GNU_SOURCE

#include "pty_core.h"

#include <assert.h>
#include <errno.h>
#include <fcntl.h>
#include <poll.h>
#include <signal.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>

static int read_until_contains(int fd, char *out, size_t cap, const char *needle, int timeout_ms) {
    size_t used = 0;
    out[0] = '\0';
    int elapsed = 0;
    while (elapsed < timeout_ms && used + 1 < cap) {
        struct pollfd pfd = {fd, POLLIN, 0};
        int pr = poll(&pfd, 1, 50);
        if (pr > 0 && (pfd.revents & POLLIN)) {
            ssize_t n = read(fd, out + used, cap - 1 - used);
            if (n > 0) {
                used += (size_t)n;
                out[used] = '\0';
                if (strstr(out, needle) != NULL) {
                    return 0;
                }
            } else {
                break;
            }
        }
        elapsed += 50;
    }
    return -1;
}

int main(void) {
    /* 1. Page size must be positive power of two >= 4096. */
    int page_size = droidnux_pty_page_size();
    printf("page_size=%d\n", page_size);
    assert(page_size >= 4096);

    /* 2. Spawn nonexistent binary must return negative errno cleanly. */
    {
        char *argv[] = {"/nonexistent/droidnux_nope", NULL};
        char *envp[] = {NULL};
        int mfd = -1;
        pid_t pid = -1;
        char err[256];
        int rc = droidnux_pty_spawn("/nonexistent/droidnux_nope", argv, envp, "/tmp", 24, 80, &mfd, &pid, err, sizeof(err));
        printf("missing_exe rc=%d err=%s\n", rc, err);
        assert(rc == -ENOENT);
        assert(mfd == -1);
    }

    /* 3. Interactive PTY spawn, command echo, resize, foreground SIGINT & exit code 42. */
    {
        char *argv[] = {"/bin/sh", "-i", NULL};
        char *envp[] = {"PATH=/usr/bin:/bin", "TERM=xterm-256color", "HOME=/tmp", NULL};
        int mfd = -1;
        pid_t pid = -1;
        char err[256];
        int rc = droidnux_pty_spawn("/bin/sh", argv, envp, "/tmp", 24, 80, &mfd, &pid, err, sizeof(err));
        assert(rc == 0);
        assert(mfd >= 0 && pid > 1);

        const char *cmd1 = "echo DROIDNUX_PTY_OK\n";
        assert(write(mfd, cmd1, strlen(cmd1)) == (ssize_t)strlen(cmd1));

        char buf[8192];
        assert(read_until_contains(mfd, buf, sizeof(buf), "DROIDNUX_PTY_OK", 5000) == 0);

        /* Resize and verify TIOCSWINSZ via stty size. */
        assert(droidnux_pty_resize(mfd, 37, 111) == 0);
        const char *cmd2 = "stty size\n";
        assert(write(mfd, cmd2, strlen(cmd2)) == (ssize_t)strlen(cmd2));
        assert(read_until_contains(mfd, buf, sizeof(buf), "37 111", 5000) == 0);

        /* Start sleep, interrupt foreground process group with SIGINT, verify shell stays alive. */
        const char *cmd3 = "sleep 30\n";
        assert(write(mfd, cmd3, strlen(cmd3)) == (ssize_t)strlen(cmd3));
        usleep(150000);
        assert(droidnux_pty_signal_fg(mfd, pid, SIGINT) == 0);
        usleep(150000);

        /* Shell must still accept commands and exit with exact code 42. */
        const char *cmd4 = "exit 42\n";
        assert(write(mfd, cmd4, strlen(cmd4)) == (ssize_t)strlen(cmd4));

        int exited = 0, code = -1, sig = -1;
        int tries = 0;
        while (!exited && tries < 100) {
            int wrc = droidnux_pty_wait(pid, 1, &exited, &code, &sig);
            assert(wrc == 0);
            if (!exited) usleep(50000);
            tries++;
        }
        printf("exit exited=%d code=%d sig=%d\n", exited, code, sig);
        assert(exited == 1);
        assert(code == 42);
        assert(droidnux_pty_close(mfd) == 0);
    }

    printf("ALL HOST PTY CORE TESTS PASSED\n");
    return 0;
}
