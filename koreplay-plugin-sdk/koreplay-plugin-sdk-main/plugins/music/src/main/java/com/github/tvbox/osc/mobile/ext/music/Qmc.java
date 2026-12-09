package com.github.tvbox.osc.mobile.ext.music;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/* loaded from: classes.dex */
public final class Qmc {
    private static final int[] ARRAY_E = {31, 0, 1, 2, 3, 4, -1, -1, 3, 4, 5, 6, 7, 8, -1, -1, 7, 8, 9, 10, 11, 12, -1, -1, 11, 12, 13, 14, 15, 16, -1, -1, 15, 16, 17, 18, 19, 20, -1, -1, 19, 20, 21, 22, 23, 24, -1, -1, 23, 24, 25, 26, 27, 28, -1, -1, 27, 28, 29, 30, 31, 30, -1, -1};
    private static final int[] ARRAY_IP = {57, 49, 41, 33, 25, 17, 9, 1, 59, 51, 43, 35, 27, 19, 11, 3, 61, 53, 45, 37, 29, 21, 13, 5, 63, 55, 47, 39, 31, 23, 15, 7, 56, 48, 40, 32, 24, 16, 8, 0, 58, 50, 42, 34, 26, 18, 10, 2, 60, 52, 44, 36, 28, 20, 12, 4, 62, 54, 46, 38, 30, 22, 14, 6};
    private static final int[] ARRAY_IP_1 = {39, 7, 47, 15, 55, 23, 63, 31, 38, 6, 46, 14, 54, 22, 62, 30, 37, 5, 45, 13, 53, 21, 61, 29, 36, 4, 44, 12, 52, 20, 60, 28, 35, 3, 43, 11, 51, 19, 59, 27, 34, 2, 42, 10, 50, 18, 58, 26, 33, 1, 41, 9, 49, 17, 57, 25, 32, 0, 40, 8, 48, 16, 56, 24};
    private static final int[] ARRAY_P = {15, 6, 19, 20, 28, 11, 27, 16, 0, 14, 22, 25, 4, 17, 30, 9, 1, 7, 23, 13, 31, 26, 2, 8, 18, 12, 29, 5, 21, 10, 3, 24};
    private static final int[] ARRAY_PC_1 = {56, 48, 40, 32, 24, 16, 8, 0, 57, 49, 41, 33, 25, 17, 9, 1, 58, 50, 42, 34, 26, 18, 10, 2, 59, 51, 43, 35, 62, 54, 46, 38, 30, 22, 14, 6, 61, 53, 45, 37, 29, 21, 13, 5, 60, 52, 44, 36, 28, 20, 12, 4, 27, 19, 11, 3};
    private static final int[] ARRAY_PC_2 = {13, 16, 10, 23, 0, 4, -1, -1, 2, 27, 14, 5, 20, 9, -1, -1, 22, 18, 11, 3, 25, 7, -1, -1, 15, 6, 26, 19, 12, 1, -1, -1, 40, 51, 30, 36, 46, 54, -1, -1, 29, 39, 50, 44, 32, 47, -1, -1, 43, 48, 38, 55, 33, 52, -1, -1, 45, 41, 49, 35, 28, 31, -1, -1};
    private static final int[] ARRAY_LS = {1, 1, 2, 2, 2, 2, 2, 2, 1, 2, 2, 2, 2, 2, 2, 1};
    private static final int[] ARRAY_LS_MASK = {0, 1048577, 3145731};
    private static final int[][] NS_BOX = {new int[]{14, 4, 3, 15, 2, 13, 5, 3, 13, 14, 6, 9, 11, 2, 0, 5, 4, 1, 10, 12, 15, 6, 9, 10, 1, 8, 12, 7, 8, 11, 7, 0, 0, 15, 10, 5, 14, 4, 9, 10, 7, 8, 12, 3, 13, 1, 3, 6, 15, 12, 6, 11, 2, 9, 5, 0, 4, 2, 11, 14, 1, 7, 8, 13}, new int[]{15, 0, 9, 5, 6, 10, 12, 9, 8, 7, 2, 12, 3, 13, 5, 2, 1, 14, 7, 8, 11, 4, 0, 3, 14, 11, 13, 6, 4, 1, 10, 15, 3, 13, 12, 11, 15, 3, 6, 0, 4, 10, 1, 7, 8, 4, 11, 14, 13, 8, 0, 6, 2, 15, 9, 5, 7, 1, 10, 12, 14, 2, 5, 9}, new int[]{10, 13, 1, 11, 6, 8, 11, 5, 9, 4, 12, 2, 15, 3, 2, 14, 0, 6, 13, 1, 3, 15, 4, 10, 14, 9, 7, 12, 5, 0, 8, 7, 13, 1, 2, 4, 3, 6, 12, 11, 0, 13, 5, 14, 6, 8, 15, 2, 7, 10, 8, 15, 4, 9, 11, 5, 9, 0, 14, 3, 10, 7, 1, 12}, new int[]{7, 10, 1, 15, 0, 12, 11, 5, 14, 9, 8, 3, 9, 7, 4, 8, 13, 6, 2, 1, 6, 11, 12, 2, 3, 0, 5, 14, 10, 13, 15, 4, 13, 3, 4, 9, 6, 10, 1, 12, 11, 0, 2, 5, 0, 13, 14, 2, 8, 15, 7, 4, 15, 1, 10, 7, 5, 6, 12, 11, 3, 8, 9, 14}, new int[]{2, 4, 8, 15, 7, 10, 13, 6, 4, 1, 3, 12, 11, 7, 14, 0, 12, 2, 5, 9, 10, 13, 0, 3, 1, 11, 15, 5, 6, 8, 9, 14, 14, 11, 5, 6, 4, 1, 3, 10, 2, 12, 15, 0, 13, 2, 8, 5, 11, 8, 0, 15, 7, 14, 9, 4, 12, 7, 10, 9, 1, 13, 6, 3}, new int[]{12, 9, 0, 7, 9, 2, 14, 1, 10, 15, 3, 4, 6, 12, 5, 11, 1, 14, 13, 0, 2, 8, 7, 13, 15, 5, 4, 10, 8, 3, 11, 6, 10, 4, 6, 11, 7, 9, 0, 6, 4, 2, 13, 1, 9, 15, 3, 8, 15, 3, 1, 14, 12, 5, 11, 0, 2, 12, 14, 7, 5, 10, 8, 13}, new int[]{4, 1, 3, 10, 15, 12, 5, 0, 2, 11, 9, 6, 8, 7, 6, 9, 11, 4, 12, 15, 0, 3, 10, 5, 14, 13, 7, 8, 13, 14, 1, 2, 13, 6, 14, 9, 4, 1, 2, 14, 11, 13, 5, 0, 1, 10, 8, 3, 0, 11, 3, 5, 9, 4, 15, 2, 7, 8, 12, 15, 10, 7, 6, 12}, new int[]{13, 7, 10, 0, 6, 9, 5, 15, 8, 4, 3, 10, 11, 14, 12, 5, 2, 11, 9, 6, 15, 12, 0, 3, 4, 1, 14, 13, 1, 2, 7, 8, 1, 2, 12, 15, 10, 4, 0, 3, 13, 14, 6, 9, 7, 8, 9, 6, 15, 1, 5, 12, 3, 10, 14, 5, 8, 7, 11, 0, 4, 13, 2, 11}};
    private static final byte[] KUWO_SECRET_KEY = {121, 108, 122, 115, 120, 107, 119, 109};
    private static final byte[] QMC_V2_KEY1 = {51, 56, 54, 90, 74, 89, 33, 64, 35, 42, 36, 37, 94, 38, 41, 40};
    private static final byte[] QMC_V2_KEY2 = {42, 42, 35, 33, 40, 35, 36, 37, 38, 94, 97, 49, 99, 90, 44, 84};
    private static final byte[] QMC_V2_PREFIX = "QQMusic EncV2,Key:".getBytes();
    private static final Map<String, Cipher> CACHE = new HashMap();

    public interface Cipher {
        byte[] decrypt(byte[] bArr, int i, long j);
    }

    private Qmc() {
    }

    public static Cipher cipherFor(String str) throws Exception {
        Map<String, Cipher> map = CACHE;
        synchronized (map) {
            Cipher cipher = map.get(str);
            if (cipher != null) {
                return cipher;
            }
            byte[] deriveQmcKey = deriveQmcKey(rawKeyFromEkey(str));
            Cipher rc4Cipher = deriveQmcKey.length > 300 ? new Rc4Cipher(deriveQmcKey) : new MapCipher(deriveQmcKey);
            if (map.size() > 16) {
                map.clear();
            }
            map.put(str, rc4Cipher);
            return rc4Cipher;
        }
    }

    private static long bitTransform(int[] iArr, int i, long j) {
        long j2 = 0;
        for (int i2 = 0; i2 < i; i2++) {
            int i3 = iArr[i2];
            if (i3 >= 0 && ((1 << i3) & j) != 0) {
                j2 |= 1 << i2;
            }
        }
        return j2;
    }

    private static long des64(long[] jArr, long j) {
        int i = 64;
        long bitTransform = bitTransform(ARRAY_IP, 64, j);
        long j2 = bitTransform & 4294967295L;
        long j3 = bitTransform >>> 32;
        int i2 = 0;
        while (i2 < jArr.length) {
            long bitTransform2 = bitTransform(ARRAY_E, i, j3) ^ jArr[i2];
            long j4 = 0;
            int i3 = 7;
            while (i3 >= 0) {
                j4 = (j4 << 4) | NS_BOX[i3][(int) ((bitTransform2 >>> (i3 * 8)) & 255)];
                i3--;
                j3 = j3;
            }
            long bitTransform3 = bitTransform(ARRAY_P, 32, j4) ^ j2;
            i2++;
            j2 = j3;
            j3 = bitTransform3;
            i = 64;
        }
        return bitTransform(ARRAY_IP_1, 64, ((j2 << 32) & (-4294967296L)) | (j3 & 4294967295L));
    }

    private static long[] subKeys(long j, int i) {
        long[] jArr = new long[16];
        long bitTransform = bitTransform(ARRAY_PC_1, 56, j);
        for (int i2 = 0; i2 < 16; i2++) {
            int i3 = ARRAY_LS[i2];
            long j2 = ARRAY_LS_MASK[i3];
            bitTransform = (((bitTransform & (~j2)) >> i3) | ((bitTransform & j2) << (28 - i3))) & (-1);
            jArr[i2] = bitTransform(ARRAY_PC_2, 64, bitTransform);
        }
        if (i == 1) {
            for (int i4 = 0; i4 < 8; i4++) {
                long j3 = jArr[i4];
                int i5 = 15 - i4;
                jArr[i4] = jArr[i5];
                jArr[i5] = j3;
            }
        }
        return jArr;
    }

    private static byte[] kuwoDesDecrypt(byte[] bArr) {
        if (bArr.length % 8 != 0) {
            throw new IllegalArgumentException("kuwo des: length not multiple of 8");
        }
        long j = 0;
        for (int i = 0; i < 8; i++) {
            j |= (255 & KUWO_SECRET_KEY[i]) << (i * 8);
        }
        long[] subKeys = subKeys(j, 1);
        byte[] bArr2 = new byte[bArr.length];
        for (int i2 = 0; i2 < bArr.length; i2 += 8) {
            long j2 = 0;
            for (int i3 = 0; i3 < 8; i3++) {
                j2 |= (bArr[i2 + i3] & 255) << (i3 * 8);
            }
            long des64 = des64(subKeys, j2);
            for (int i4 = 0; i4 < 8; i4++) {
                bArr2[i2 + i4] = (byte) ((des64 >>> (i4 * 8)) & 255);
            }
        }
        return bArr2;
    }

    private static String kuwoB64Decrypt(String str) throws Exception {
        byte[] kuwoDesDecrypt = kuwoDesDecrypt(Base64.getDecoder().decode(str));
        int length = kuwoDesDecrypt.length;
        while (length > 0 && kuwoDesDecrypt[length - 1] == 0) {
            length--;
        }
        return new String(kuwoDesDecrypt, 0, length, "UTF-8");
    }

    private static byte[] rawKeyFromEkey(String str) throws Exception {
        String kuwoB64Decrypt = kuwoB64Decrypt(str);
        int[] iArr = {704, 364};
        for (int i = 0; i < 2; i++) {
            int i2 = iArr[i];
            if (kuwoB64Decrypt.length() >= i2) {
                String substring = kuwoB64Decrypt.substring(kuwoB64Decrypt.length() - i2);
                try {
                    Base64.getDecoder().decode(substring);
                    return substring.getBytes("US-ASCII");
                } catch (Exception e) {
                }
            }
        }
        throw new IllegalArgumentException("cannot extract QMC raw key from ekey");
    }

    private static byte[] simpleMakeKey(int i, int i2) {
        byte[] bArr = new byte[i2];
        for (int i3 = 0; i3 < i2; i3++) {
            bArr[i3] = (byte) (((int) (Math.abs(Math.tan(i + (i3 * 0.1d))) * 100.0d)) & 255);
        }
        return bArr;
    }

    private static int be32(byte[] bArr, int i) {
        return (bArr[i + 3] & 255) | ((bArr[i] & 255) << 24) | ((bArr[i + 1] & 255) << 16) | ((bArr[i + 2] & 255) << 8);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void teaBlock(byte[] bArr, int i, byte[] bArr2, byte[] bArr3, int i2) {
        int be32 = be32(bArr, i);
        int be322 = be32(bArr, i + 4);
        int be323 = be32(bArr2, 0);
        int be324 = be32(bArr2, 4);
        int be325 = be32(bArr2, 8);
        int be326 = be32(bArr2, 12);
        int i3 = -478700656;
        for (int i4 = 0; i4 < 16; i4++) {
            be322 -= (((be32 << 4) + be325) ^ (be32 + i3)) ^ ((be32 >>> 5) + be326);
            be32 -= (((be322 << 4) + be323) ^ (be322 + i3)) ^ ((be322 >>> 5) + be324);
            i3 -= -1640531527;
        }
        bArr3[i2] = (byte) (be32 >>> 24);
        bArr3[i2 + 1] = (byte) (be32 >>> 16);
        bArr3[i2 + 2] = (byte) (be32 >>> 8);
        bArr3[i2 + 3] = (byte) be32;
        bArr3[i2 + 4] = (byte) (be322 >>> 24);
        bArr3[i2 + 5] = (byte) (be322 >>> 16);
        bArr3[i2 + 6] = (byte) (be322 >>> 8);
        bArr3[i2 + 7] = (byte) be322;
    }

    private static final class TeaState {
        final byte[] cur;
        final byte[] dec;
        int dest;
        byte[] inp;
        byte[] key;
        int pos;
        final byte[] prev;

        private TeaState() {
            this.dec = new byte[8];
            this.prev = new byte[8];
            this.cur = new byte[8];
        }

        void nxt() {
            System.arraycopy(this.cur, 0, this.prev, 0, 8);
            int i = this.pos;
            int i2 = i + 8;
            byte[] bArr = this.inp;
            if (i2 > bArr.length) {
                throw new IllegalArgumentException("tea buffer end");
            }
            System.arraycopy(bArr, i, this.cur, 0, 8);
            byte[] bArr2 = new byte[8];
            for (int i3 = 0; i3 < 8; i3++) {
                bArr2[i3] = (byte) (this.dec[i3] ^ this.cur[i3]);
            }
            Qmc.teaBlock(bArr2, 0, this.key, this.dec, 0);
            this.pos += 8;
            this.dest = 0;
        }
    }

    private static byte[] tencentTeaDecrypt(byte[] bArr, byte[] bArr2) {
        if (bArr.length % 8 != 0 || bArr.length < 16 || bArr2.length != 16) {
            throw new IllegalArgumentException("bad tea input");
        }
        TeaState teaState = new TeaState();
        teaState.inp = bArr;
        teaState.key = bArr2;
        int i = 0;
        teaBlock(bArr, 0, bArr2, teaState.dec, 0);
        System.arraycopy(bArr, 0, teaState.cur, 0, 8);
        int i2 = (teaState.dec[0] & 7) + 1;
        int length = bArr.length - ((i2 + 2) + 7);
        if (length < 0) {
            throw new IllegalArgumentException("bad tea padding");
        }
        byte[] bArr3 = new byte[length];
        teaState.pos = 8;
        teaState.dest = i2;
        int i3 = 1;
        while (i3 <= 2) {
            if (teaState.dest < 8) {
                teaState.dest++;
                i3++;
            } else {
                teaState.nxt();
            }
        }
        while (i < length) {
            if (teaState.dest < 8) {
                bArr3[i] = (byte) (teaState.dec[teaState.dest] ^ teaState.prev[teaState.dest]);
                teaState.dest++;
                i++;
            } else {
                teaState.nxt();
            }
        }
        int i4 = 1;
        while (i4 <= 7) {
            if (teaState.dest < 8) {
                if (teaState.dec[teaState.dest] != teaState.prev[teaState.dest]) {
                    throw new IllegalArgumentException("tea zero check failed");
                }
                teaState.dest++;
                i4++;
            } else {
                teaState.nxt();
            }
        }
        return bArr3;
    }

    private static byte[] deriveKeyV1(byte[] bArr) {
        if (bArr.length < 16) {
            throw new IllegalArgumentException("key too short");
        }
        byte[] simpleMakeKey = simpleMakeKey(106, 8);
        byte[] bArr2 = new byte[16];
        for (int i = 0; i < 8; i++) {
            int i2 = i << 1;
            bArr2[i2] = simpleMakeKey[i];
            bArr2[i2 + 1] = bArr[i];
        }
        int length = bArr.length - 8;
        byte[] bArr3 = new byte[length];
        System.arraycopy(bArr, 8, bArr3, 0, length);
        byte[] tencentTeaDecrypt = tencentTeaDecrypt(bArr3, bArr2);
        byte[] bArr4 = new byte[tencentTeaDecrypt.length + 8];
        System.arraycopy(bArr, 0, bArr4, 0, 8);
        System.arraycopy(tencentTeaDecrypt, 0, bArr4, 8, tencentTeaDecrypt.length);
        return bArr4;
    }

    private static boolean startsWith(byte[] bArr, byte[] bArr2) {
        if (bArr.length < bArr2.length) {
            return false;
        }
        for (int i = 0; i < bArr2.length; i++) {
            if (bArr[i] != bArr2[i]) {
                return false;
            }
        }
        return true;
    }

    private static byte[] deriveQmcKey(byte[] bArr) {
        byte[] decode = Base64.getDecoder().decode(bArr);
        byte[] bArr2 = QMC_V2_PREFIX;
        if (startsWith(decode, bArr2)) {
            int length = decode.length - bArr2.length;
            byte[] bArr3 = new byte[length];
            System.arraycopy(decode, bArr2.length, bArr3, 0, length);
            decode = Base64.getDecoder().decode(tencentTeaDecrypt(tencentTeaDecrypt(bArr3, QMC_V2_KEY1), QMC_V2_KEY2));
        }
        return deriveKeyV1(decode);
    }

    private static final class MapCipher implements Cipher {
        private final byte[] table = new byte[32768];

        MapCipher(byte[] bArr) {
            int length = bArr.length;
            for (int i = 0; i < 32768; i++) {
                int i2 = ((i * i) + 71214) % length;
                int i3 = bArr[i2] & 255;
                int i4 = ((i2 & 7) + 4) % 8;
                this.table[i] = (byte) (((i3 >> i4) | (i3 << i4)) & 255);
            }
        }

        @Override // com.github.tvbox.osc.mobile.webhome.Qmc.Cipher
        public byte[] decrypt(byte[] bArr, int i, long j) {
            int i2;
            int min;
            byte[] bArr2 = new byte[i];
            int i3 = 0;
            while (i > 0) {
                if (j <= 32767) {
                    i2 = (int) j;
                    min = Math.min(i, 32768 - i2);
                } else {
                    i2 = (int) (j % 32767);
                    min = Math.min(i, 32767 - i2);
                }
                for (int i4 = 0; i4 < min; i4++) {
                    int i5 = i3 + i4;
                    bArr2[i5] = (byte) (bArr[i5] ^ this.table[i2 + i4]);
                }
                i3 += min;
                j += min;
                i -= min;
            }
            return bArr2;
        }
    }

    private static final class Rc4Cipher implements Cipher {
        private static final int FIRST = 128;
        private static final int SEG = 5120;
        private final int[] box0;
        private final long hash;
        private final byte[] key;
        private final int size;

        Rc4Cipher(byte[] bArr) {
            this.key = bArr;
            int length = bArr.length;
            this.size = length;
            int[] iArr = new int[length];
            for (int i = 0; i < length; i++) {
                iArr[i] = i & 255;
            }
            int i2 = 0;
            for (int i3 = 0; i3 < length; i3++) {
                int i4 = iArr[i3];
                i2 = ((i2 + i4) + (bArr[i3 % length] & 255)) % length;
                iArr[i3] = iArr[i2];
                iArr[i2] = i4;
            }
            this.box0 = iArr;
            long j = 1;
            for (byte b : bArr) {
                int i5 = b & 255;
                if (i5 != 0) {
                    long j2 = (i5 * j) & 4294967295L;
                    if (j2 == 0 || j2 <= j) {
                        break;
                    } else {
                        j = j2;
                    }
                }
            }
            this.hash = j;
        }

        private int skip(long j) {
            byte[] key = this.key;
            int size = this.size;
            int keyByte = key[(int) (j % size)] & 255;
            if (keyByte == 0) {
                return 0;
            }
            double result = (double) this.hash / ((j + 1) * keyByte) * 100.0;
            return (int) (((long) result) % size);
        }

        private void firstInto(byte[] bArr, int i, int i2, long j, byte[] bArr2, int i3) {
            for (int i4 = 0; i4 < i2; i4++) {
                bArr2[i3 + i4] = (byte) (bArr[i + i4] ^ (this.key[skip(i4 + j)] & 255));
            }
        }

        private void segmentInto(byte[] bArr, int i, int i2, long j, byte[] bArr2, int i3) {
            System.arraycopy(bArr, i, bArr2, i3, i2);
            int[] iArr = (int[]) this.box0.clone();
            int i4 = this.size;
            long skip = (j % 5120) + skip(j / 5120);
            int i5 = 0;
            int i6 = 0;
            for (long j2 = 0; j2 < i2 + skip; j2++) {
                i5 = (i5 + 1) % i4;
                int i7 = iArr[i5];
                i6 = (i6 + i7) % i4;
                int i8 = iArr[i6];
                iArr[i5] = i8;
                iArr[i6] = i7;
                if (j2 >= skip) {
                    int i9 = ((int) (j2 - skip)) + i3;
                    bArr2[i9] = (byte) (iArr[(i8 + i7) % i4] ^ bArr2[i9]);
                }
            }
        }

        @Override // com.github.tvbox.osc.mobile.webhome.Qmc.Cipher
        public byte[] decrypt(byte[] bArr, int i, long j) {
            long j2;
            int i2;
            int i3;
            byte[] bArr2 = new byte[i];
            if (j < 128) {
                int min = Math.min(i, (int) (128 - j));
                firstInto(bArr, 0, min, j, bArr2, 0);
                long j3 = j + min;
                int i4 = i - min;
                int i5 = 0 + min;
                if (i4 == 0) {
                    return bArr2;
                }
                i2 = i4;
                i3 = i5;
                j2 = j3;
            } else {
                j2 = j;
                i2 = i;
                i3 = 0;
            }
            long j4 = j2 % 5120;
            if (j4 != 0) {
                int min2 = Math.min(i2, (int) (5120 - j4));
                segmentInto(bArr, i3, min2, j2, bArr2, i3);
                j2 += min2;
                i2 -= min2;
                i3 += min2;
                if (i2 == 0) {
                    return bArr2;
                }
            }
            while (i2 > SEG) {
                segmentInto(bArr, i3, SEG, j2, bArr2, i3);
                j2 += 5120;
                i2 -= 5120;
                i3 += SEG;
            }
            if (i2 > 0) {
                segmentInto(bArr, i3, i2, j2, bArr2, i3);
            }
            return bArr2;
        }
    }
}
