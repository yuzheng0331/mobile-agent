package defpackage;

import java.io.IOException;
import java.util.Iterator;

/* JADX INFO: renamed from: z, reason: case insensitive filesystem */
/* JADX INFO: loaded from: assets/cp.dat */
public abstract class AbstractC0053z extends AbstractC0045v implements Iterable {
    public final InterfaceC0016g[] a;
    public final boolean b;

    static {
        new C0003b(AbstractC0053z.class, 7);
    }

    public AbstractC0053z() {
        this.a = C0018h.d;
        this.b = true;
    }

    public AbstractC0053z(C0018h c0018h) {
        if (c0018h == null) {
            throw new NullPointerException("'elementVector' cannot be null");
        }
        InterfaceC0016g[] interfaceC0016gArrC = c0018h.c();
        this.a = interfaceC0016gArrC;
        this.b = interfaceC0016gArrC.length < 2;
    }

    public AbstractC0053z(AbstractC0045v abstractC0045v) {
        this.a = new InterfaceC0016g[]{abstractC0045v};
        this.b = true;
    }

    public AbstractC0053z(boolean z, InterfaceC0016g[] interfaceC0016gArr) {
        this.a = interfaceC0016gArr;
        this.b = z || interfaceC0016gArr.length < 2;
    }

    public static byte[] r(InterfaceC0016g interfaceC0016g) {
        try {
            return interfaceC0016g.e().h();
        } catch (IOException unused) {
            throw new IllegalArgumentException("cannot encode object added to SET");
        }
    }

    public static boolean s(byte[] bArr, byte[] bArr2) {
        int i = bArr[0] & (-33);
        int i2 = bArr2[0] & (-33);
        if (i != i2) {
            return i < i2;
        }
        int iMin = Math.min(bArr.length, bArr2.length) - 1;
        for (int i3 = 1; i3 < iMin; i3++) {
            byte b = bArr[i3];
            byte b2 = bArr2[i3];
            if (b != b2) {
                return (b & 255) < (b2 & 255);
            }
        }
        return (bArr[iMin] & 255) <= (bArr2[iMin] & 255);
    }

    @Override // defpackage.AbstractC0045v, defpackage.AbstractC0030n
    public final int hashCode() {
        InterfaceC0016g[] interfaceC0016gArr = this.a;
        int length = interfaceC0016gArr.length;
        int iHashCode = length + 1;
        while (true) {
            length--;
            if (length < 0) {
                return iHashCode;
            }
            iHashCode += interfaceC0016gArr[length].e().hashCode();
        }
    }

    @Override // defpackage.AbstractC0045v
    public final boolean i(AbstractC0045v abstractC0045v) {
        if (abstractC0045v instanceof AbstractC0053z) {
            AbstractC0053z abstractC0053z = (AbstractC0053z) abstractC0045v;
            int length = this.a.length;
            if (abstractC0053z.a.length == length) {
                C0040s0 c0040s0 = (C0040s0) p();
                C0040s0 c0040s1 = (C0040s0) abstractC0053z.p();
                for (int i = 0; i < length; i++) {
                    AbstractC0045v abstractC0045vE = c0040s0.a[i].e();
                    AbstractC0045v abstractC0045vE2 = c0040s1.a[i].e();
                    if (abstractC0045vE == abstractC0045vE2 || abstractC0045vE.i(abstractC0045vE2)) {
                    }
                }
                return true;
            }
        }
        return false;
    }

    @Override // java.lang.Iterable
    public final Iterator iterator() {
        InterfaceC0016g[] interfaceC0016gArr = this.a;
        return new G(interfaceC0016gArr.length < 1 ? C0018h.d : (InterfaceC0016g[]) interfaceC0016gArr.clone());
    }

    @Override // defpackage.AbstractC0045v
    public final boolean k() {
        return true;
    }

    @Override // defpackage.AbstractC0045v
    public AbstractC0045v p() {
        int i;
        boolean z = this.b;
        InterfaceC0016g[] interfaceC0016gArr = this.a;
        if (!z) {
            interfaceC0016gArr = (InterfaceC0016g[]) interfaceC0016gArr.clone();
            int length = interfaceC0016gArr.length;
            if (length >= 2) {
                InterfaceC0016g interfaceC0016g = interfaceC0016gArr[0];
                InterfaceC0016g interfaceC0016g2 = interfaceC0016gArr[1];
                byte[] bArrR = r(interfaceC0016g);
                byte[] bArrR2 = r(interfaceC0016g2);
                if (s(bArrR2, bArrR)) {
                    interfaceC0016g2 = interfaceC0016g;
                    interfaceC0016g = interfaceC0016g2;
                    bArrR2 = bArrR;
                    bArrR = bArrR2;
                }
                for (int i2 = 2; i2 < length; i2++) {
                    InterfaceC0016g interfaceC0016g3 = interfaceC0016gArr[i2];
                    byte[] bArrR3 = r(interfaceC0016g3);
                    if (s(bArrR2, bArrR3)) {
                        interfaceC0016gArr[i2 - 2] = interfaceC0016g;
                        interfaceC0016g = interfaceC0016g2;
                        bArrR = bArrR2;
                        interfaceC0016g2 = interfaceC0016g3;
                        bArrR2 = bArrR3;
                    } else if (s(bArrR, bArrR3)) {
                        interfaceC0016gArr[i2 - 2] = interfaceC0016g;
                        interfaceC0016g = interfaceC0016g3;
                        bArrR = bArrR3;
                    } else {
                        int i3 = i2 - 1;
                        while (true) {
                            i = i3 - 1;
                            if (i <= 0) {
                                break;
                            }
                            InterfaceC0016g interfaceC0016g4 = interfaceC0016gArr[i3 - 2];
                            if (s(r(interfaceC0016g4), bArrR3)) {
                                break;
                            }
                            interfaceC0016gArr[i] = interfaceC0016g4;
                            i3 = i;
                        }
                        interfaceC0016gArr[i] = interfaceC0016g3;
                    }
                }
                interfaceC0016gArr[length - 2] = interfaceC0016g;
                interfaceC0016gArr[length - 1] = interfaceC0016g2;
            }
        }
        C0040s0 c0040s0 = new C0040s0(true, interfaceC0016gArr);
        c0040s0.c = -1;
        return c0040s0;
    }

    @Override // defpackage.AbstractC0045v
    public AbstractC0045v q() {
        return new F0(this.b, this.a);
    }

    public final String toString() {
        InterfaceC0016g[] interfaceC0016gArr = this.a;
        int length = interfaceC0016gArr.length;
        if (length == 0) {
            return "[]";
        }
        StringBuffer stringBuffer = new StringBuffer("[");
        int i = 0;
        while (true) {
            stringBuffer.append(interfaceC0016gArr[i]);
            i++;
            if (i >= length) {
                stringBuffer.append(']');
                return stringBuffer.toString();
            }
            stringBuffer.append(", ");
        }
    }
}
