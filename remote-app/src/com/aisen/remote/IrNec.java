package com.aisen.remote;

import android.hardware.ConsumerIrManager;

final class IrNec {
    static final int FREQ_HZ = 38000;
    static final int HEADER_MAIN = 0x4040;
    static final int HEADER_FAC = 0x8890;

    static final int[] DIGIT_CMDS = {
        0x0045, 0x0001, 0x0002, 0x0003, 0x0004,
        0x0005, 0x0006, 0x0007, 0x0008, 0x0009
    };

    static int[] encode(int header16, int cmd8) {
        int b0 = (header16 >> 8) & 0xFF;
        int b1 = header16 & 0xFF;
        int b2 = cmd8 & 0xFF;
        int b3 = (~cmd8) & 0xFF;
        int[] bytes = { b0, b1, b2, b3 };
        int[] pat = new int[67];
        int p = 0;
        pat[p++] = 9000;
        pat[p++] = 4500;
        for (int b : bytes) {
            for (int bit = 0; bit < 8; bit++) {
                pat[p++] = 562;
                pat[p++] = ((b >> bit) & 1) != 0 ? 1687 : 562;
            }
        }
        pat[p] = 562;
        return pat;
    }

    static boolean send(ConsumerIrManager ir, int header16, int cmd8) {
        if (ir == null || !ir.hasIrEmitter()) {
            return false;
        }
        ir.transmit(FREQ_HZ, encode(header16, cmd8));
        return true;
    }
}
