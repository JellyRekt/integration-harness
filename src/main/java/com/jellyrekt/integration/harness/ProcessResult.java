package org.jconomy.extension.testing;

record ProcessResult(
        int exitCode,
        String stdout,
        String stderr,
        boolean timedOut
) {

    boolean isSuccess() {
        return exitCode == 0 && !timedOut;
    }
}
