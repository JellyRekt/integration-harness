package org.jconomy.integration.spigot.harness;

final class LoudProcess {

    static final int LINES = 40_000;
    static final String LINE = "x".repeat(40);

    private LoudProcess() {
    }

    public static void main(String[] args) {
        var out = new StringBuilder();
        for (int i = 0; i < LINES; i++) {
            out.append(LINE).append('\n');
        }
        System.out.print(out);
        System.out.flush();
    }
}
