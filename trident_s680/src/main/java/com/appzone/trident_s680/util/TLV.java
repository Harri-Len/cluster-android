package com.appzone.trident_s680.util;

public class TLV {
    private String tag;
    private int length;
    private String value;
    public TLV(String tag, int length, String value) {
        this.length = length;
        this.tag = tag;
        this.value = value;
    }
    public String getTag() {
        return tag;
    }
    public void setTag(String tag) {
        this.tag = tag;
    }
    public int getLength() {
        return length;
    }
    public void setLength(int length) {
        this.length = length;
    }
    public String getValue() {
        return value;
    }
    public void setValue(String value) {
        this.value = value;
    }
    public byte[] getByteValue() {
        return value == null ? null : ByteUtils.hexString2ByteArray(value);
    }
    @Override
    public String toString() {
        return "tag=[" + this.tag + "]," + "length=[" + this.length + "],"
                + "value=[" + this.value + "]";
    }
    public String toHexString() {
        String length = getValueLenStr(this.length);
        return tag + length + value;
    }
    private static String getValueLenStr(int len) {
        int offset = 0;
        byte[] temp = new byte[4];
        if (len < 128) {
            temp[offset++] = (byte) len;
        } else if (len < 256) {
            temp[offset++] = (byte) 0x81;
            temp[offset++] = (byte) len;
        } else {
            temp[offset++] = (byte) 0x82;
            temp[offset++] = (byte) (len >> 8);
            temp[offset++] = (byte) len;
        }
        byte[] lenBytes = new byte[offset];
        System.arraycopy(temp, 0, lenBytes, 0, offset);
        return ByteUtils.byteArray2HexString(lenBytes);
    }
    public static byte hexChar2Byte(char c) {
        if (c >= '0' && c <= '9') {
            return (byte) (c - '0');
        } else if (c >= 'a' && c <= 'f') {
            return (byte) (c - 'a' + 10);
        } else if (c >= 'A' && c <= 'F') {
            return (byte) (c - 'A' + 10);
        } else {
            return -1;
        }
    }
}