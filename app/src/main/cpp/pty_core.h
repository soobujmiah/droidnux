#ifndef DROIDNUX_PTY_CORE_H
#define DROIDNUX_PTY_CORE_H

#include <stddef.h>
#include <sys/types.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * Spawns an executable connected to a newly allocated pseudo-terminal (PTY).
 * The child becomes session leader & process group leader (pgid == pid), so signals
 * sent via droidnux_pty_signal target the entire process group cleanly.
 *
 * Returns 0 on success, or negative errno on failure (with human-readable err_buf).
 */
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
);

int droidnux_pty_resize(int master_fd, int rows, int cols);

int droidnux_pty_signal(pid_t pid, int sig);

/**
 * Signals the PTY foreground process group (via TIOCGPGRP) when available so
 * SIGINT/SIGQUIT interrupt foreground children under interactive shells.
 * Termination signals (SIGTERM/SIGKILL/SIGHUP) target both foreground and shell groups.
 */
int droidnux_pty_signal_fg(int master_fd, pid_t shell_pid, int sig);

/**
 * Checks or waits for child process completion.
 * Sets *out_exited = 1 if finished (filling *out_exit_code or *out_term_signal).
 * Returns 0 on success, or negative errno on error.
 */
int droidnux_pty_wait(
    pid_t pid,
    int non_blocking,
    int *out_exited,
    int *out_exit_code,
    int *out_term_signal
);

int droidnux_pty_close(int master_fd);

int droidnux_pty_page_size(void);

#ifdef __cplusplus
}
#endif

#endif /* DROIDNUX_PTY_CORE_H */
