package defpackage;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;

/* JADX INFO: loaded from: assets/cp.dat */
public class C extends AbstractC0045v {
    public final byte[] a;

    public C(String str) {
        this.a = u1.b(str);
        try {
            H0.a(new SimpleDateFormat("yyMMddHHmmssz").parse(r()));
        } catch (ParseException e) {
            throw new IllegalArgumentException("invalid date string: " + e.getMessage());
        }
    }

    public C(byte[] bArr) {
        byte b;
        byte b2;
        if (bArr.length < 2) {
            throw new IllegalArgumentException("UTCTime string too short");
        }
        this.a = bArr;
        if (bArr.length <= 0 || (b = bArr[0]) < 48 || b > 57 || bArr.length <= 1 || (b2 = bArr[1]) < 48 || b2 > 57) {
            throw new IllegalArgumentException("illegal characters in UTCTime string");
        }
    }

    @Override // defpackage.AbstractC0045v, defpackage.AbstractC0030n
    public final int hashCode() {
        return D.f(this.a);
    }

    @Override // defpackage.AbstractC0045v
    public final boolean i(AbstractC0045v abstractC0045v) {
        if (!(abstractC0045v instanceof C)) {
            return false;
        }
        return Arrays.equals(this.a, ((C) abstractC0045v).a);
    }

    @Override // defpackage.AbstractC0045v
    public final void j(C0041t c0041t, boolean z) throws IOException {
        c0041t.j(z, 23, this.a);
    }

    @Override // defpackage.AbstractC0045v
    public final boolean k() {
        return false;
    }

    @Override // defpackage.AbstractC0045v
    public final int m(boolean z) {
        return C0041t.d(z, this.a.length);
    }

    public final String r() {
        StringBuilder sb;
        String strSubstring;
        String strA = u1.a(this.a);
        if (strA.indexOf(45) >= 0 || strA.indexOf(43) >= 0) {
            int iIndexOf = strA.indexOf(45);
            if (iIndexOf < 0) {
                iIndexOf = strA.indexOf(43);
            }
            if (iIndexOf == strA.length() - 3) {
                strA = strA.concat("00");
            }
            if (iIndexOf == 10) {
                sb = new StringBuilder();
                sb.append(strA.substring(0, 10));
                sb.append("00GMT");
                sb.append(strA.substring(10, 13));
                sb.append(":");
                strSubstring = strA.substring(13, 15);
            } else {
                sb = new StringBuilder();
                sb.append(strA.substring(0, 12));
                sb.append("GMT");
                sb.append(strA.substring(12, 15));
                sb.append(":");
                strSubstring = strA.substring(15, 17);
            }
        } else if (strA.length() == 11) {
            sb = new StringBuilder();
            sb.append(strA.substring(0, 10));
            strSubstring = "00GMT+00:00";
        } else {
            sb = new StringBuilder();
            sb.append(strA.substring(0, 12));
            strSubstring = "GMT+00:00";
        }
        sb.append(strSubstring);
        return sb.toString();
    }

    public final String toString() {
        return u1.a(this.a);
    }
}
