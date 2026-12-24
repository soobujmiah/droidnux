#define _GNU_SOURCE

#include "pty_core.h"

#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <termios.h>
#include <unistd.h>

static void write_err(char *buf, size_t cap, const char *prefix, int err) {
    if (!buf || cap == 0) return;
    snprintf(buf, cap, "%s: %s (errno=%d)", prefix, strerror(err), err);
}

static void report_child_errno(int pipe_wr, int err) {
    ssize_t ignored = write(pipe_wr, &err, sizeof(err));
    (void)ignored;
}

int droidnux_pty_spawn(
    const char *executable,
    char *const argv[],
    char *const envp[],
    const char *cwd,
    int rows,
    int cols,
    int *out_master_fd,
    pid_t *out_pid,
    char *err_buf,
    size_t err_cap
) {
    if (!executable || !argv || !out_master_fd || !out_pid) {
        write_err(err_buf, err_cap, "invalid arguments", EINVAL);
        return -EINVAL;
    }
    if (rows < 4) rows = 24;
    if (cols < 16) cols = 80;

    int master_fd = posix_openpt(O_RDWR | O_NOCTTY | O_CLOEXEC);
    if (master_fd < 0) {
        int err = errno;
        write_err(err_buf, err_cap, "posix_openpt failed", err);
        return -err;
    }

    if (grantpt(master_fd) != 0) {
        int err = errno;
        close(master_fd);
        write_err(err_buf, err_cap, "grantpt failed", err);
        return -err;
    }

    if (unlockpt(master_fd) != 0) {
        int err = errno;
        close(master_fd);
        write_err(err_buf, err_cap, "unlockpt failed", err);
        return -err;
    }

    char slave_name[128];
    if (ptsname_r(master_fd, slave_name, sizeof(slave_name)) != 0) {
        int err = errno;
        close(master_fd);
        write_err(err_buf, err_cap, "ptsname_r failed", err);
        return -err;
    }

    int err_pipe[2] = {-1, -1};
    if (pipe2(err_pipe, O_CLOEXEC) != 0) {
        int err = errno;
        close(master_fd);
        write_err(err_buf, err_cap, "pipe2 failed", err);
        return -err;
    }

    pid_t pid = fork();
    if (pid < 0) {
        int err = errno;
        close(err_pipe[0]);
        close(err_pipe[1]);
        close(master_fd);
        write_err(err_buf, err_cap, "fork failed", err);
        return -err;
    }

    if (pid == 0) {
        /* Child process: establish new session & controlling PTY. */
        close(err_pipe[0]);
        close(master_fd);

        if (setsid() < 0) {
            report_child_errno(err_pipe[1], errno);
            _exit(126);
        }

        int slave_fd = open(slave_name, O_RDWR);
        if (slave_fd < 0) {
            report_child_errno(err_pipe[1], errno);
            _exit(126);
        }

        if (ioctl(slave_fd, TIOCSCTTY, 0) < 0) {
            report_child_errno(err_pipe[1], errno);
            _exit(126);
        }

        struct winsize ws;
        memset(&ws, 0, sizeof(ws));
        ws.ws_row = (unsigned short)rows;
        ws.ws_col = (unsigned short)cols;
        (void)ioctl(slave_fd, TIOCSWINSZ, &ws);

        if (dup2(slave_fd, STDIN_FILENO) < 0 ||
            dup2(slave_fd, STDOUT_FILENO) < 0 ||
            dup2(slave_fd, STDERR_FILENO) < 0) {
            report_child_errno(err_pipe[1], errno);
            _exit(126);
        }
        if (slave_fd > STDERR_FILENO) {
            close(slave_fd);
        }

        /* Restore default signal handlers for child execution. */
        signal(SIGINT, SIG_DFL);
        signal(SIGQUIT, SIG_DFL);
        signal(SIGPIPE, SIG_DFL);
        signal(SIGTERM, SIG_DFL);
        signal(SIGHUP, SIG_DFL);
        signal(SIGCHLD, SIG_DFL);

        if (cwd && cwd[0] != '\0') {
            if (chdir(cwd) != 0) {
                report_child_errno(err_pipe[1], errno);
                _exit(126);
            }
        }

        if (envp) {
            execve(executable, argv, envp);
        } else {
            char *empty_env[] = {NULL};
            execve(executable, argv, empty_env);
        }

        int exec_err = errno;
        report_child_errno(err_pipe[1], exec_err);
        _exit(exec_err == ENOENT ? 127 : 126);
    }

    /* Parent process: wait for CLOEXEC EOF or child errno. */
    close(err_pipe[1]);
    int child_err = 0;
    ssize_t nread;
    do {
        nread = read(err_pipe[0], &child_err, sizeof(child_err));
    } while (nread < 0 && errno == EINTR);
    close(err_pipe[0]);

    if (nread == (ssize_t)sizeof(child_err) && child_err != 0) {
        int status = 0;
        while (waitpid(pid, &status, 0) < 0 && errno == EINTR) {}
        close(master_fd);
        write_err(err_buf, err_cap, "child exec failed", child_err);
        return -child_err;
    }

    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short)rows;
    ws.ws_col = (unsigned short)cols;
    (void)ioctl(master_fd, TIOCSWINSZ, &ws);

    *out_master_fd = master_fd;
    *out_pid = pid;
    return 0;
}

int droidnux_pty_resize(int master_fd, int rows, int cols) {
    if (master_fd < 0 || rows < 1 || cols < 1) {
        return -EINVAL;
    }
    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short)rows;
    ws.ws_col = (unsigned short)cols;
    if (ioctl(master_fd, TIOCSWINSZ, &ws) < 0) {
        return -errno;
    }
    return 0;
}

int droidnux_pty_signal(pid_t pid, int sig) {
    if (pid <= 1 || sig <= 0) {
        return -EINVAL;
    }
    /* Negative PID targets the entire process group established by setsid(). */
    if (kill(-pid, sig) < 0) {
        int err = errno;
        if (err == ESRCH) {
            if (kill(pid, sig) < 0) {
                return -errno;
            }
            return 0;
        }
        return -err;
    }
    return 0;
}

int droidnux_pty_signal_fg(int master_fd, pid_t shell_pid, int sig) {
    if (shell_pid <= 1 || sig <= 0) {
        return -EINVAL;
    }
    pid_t fg = -1;
    if (master_fd >= 0 && ioctl(master_fd, TIOCGPGRP, &fg) == 0 && fg > 1) {
        if (sig == SIGINT || sig == SIGQUIT) {
            if (kill(-fg, sig) == 0) {
                return 0;
            }
            return droidnux_pty_signal(shell_pid, sig);
        }
        /* For termination signals, target foreground group AND shell group. */
        if (fg != shell_pid) {
            (void)kill(-fg, sig);
        }
    }
    return droidnux_pty_signal(shell_pid, sig);
}

int droidnux_pty_wait(
    pid_t pid,
    int non_blocking,
    int *out_exited,
    int *out_exit_code,
    int *out_term_signal
) {
    if (pid <= 1 || !out_exited || !out_exit_code || !out_term_signal) {
        return -EINVAL;
    }
    *out_exited = 0;
    *out_exit_code = 0;
    *out_term_signal = 0;

    int status = 0;
    int options = non_blocking ? WNOHANG : 0;
    pid_t res;
    do {
        res = waitpid(pid, &status, options);
    } while (res < 0 && errno == EINTR);

    if (res == 0) {
        return 0; /* Still running */
    }
    if (res < 0) {
        return -errno;
    }
    *out_exited = 1;
    if (WIFEXITED(status)) {
        *out_exit_code = WEXITSTATUS(status);
    } else if (WIFSIGNALED(status)) {
        *out_term_signal = WTERMSIG(status);
    }
    return 0;
}

int droidnux_pty_close(int master_fd) {
    if (master_fd < 0) {
        return 0;
    }
    if (close(master_fd) < 0) {
        return -errno;
    }
    return 0;
}

int droidnux_pty_page_size(void) {
    long size = sysconf(_SC_PAGESIZE);
    return (size > 0 && size <= 1048576) ? (int)size : 4096;
}
