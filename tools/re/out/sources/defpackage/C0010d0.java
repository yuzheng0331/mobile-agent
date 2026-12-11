package defpackage;

import java.io.IOException;
import java.io.InputStream;

/* JADX INFO: renamed from: d0, reason: case insensitive filesystem */
/* JADX INFO: loaded from: assets/cp.dat */
public final class C0010d0 extends InputStream {
    public final A a;
    public boolean b = true;
    public InputStream c;

    public C0010d0(A a) {
        this.a = a;
    }

    public final InterfaceC0039s a() throws IOException {
        A a = this.a;
        int i = a.a.read();
        InterfaceC0016g interfaceC0016gA = i < 0 ? null : a.a(i);
        if (interfaceC0016gA == null) {
            return null;
        }
        if (interfaceC0016gA instanceof InterfaceC0039s) {
            return (InterfaceC0039s) interfaceC0016gA;
        }
        throw new IOException("unknown object encountered: " + interfaceC0016gA.getClass());
    }

    @Override // java.io.InputStream
    public final int read() throws IOException {
        InterfaceC0039s interfaceC0039sA;
        if (this.c == null) {
            if (!this.b || (interfaceC0039sA = a()) == null) {
                return -1;
            }
            this.b = false;
            this.c = interfaceC0039sA.c();
        }
        while (true) {
            int i = this.c.read();
            if (i >= 0) {
                return i;
            }
            InterfaceC0039s interfaceC0039sA2 = a();
            if (interfaceC0039sA2 == null) {
                this.c = null;
                return -1;
            }
            this.c = interfaceC0039sA2.c();
        }
    }

    @Override // java.io.InputStream
    public final int read(byte[] bArr, int i, int i2) throws IOException {
        InterfaceC0039s interfaceC0039sA;
        int i3 = 0;
        if (this.c == null) {
            if (!this.b || (interfaceC0039sA = a()) == null) {
                return -1;
            }
            this.b = false;
            this.c = interfaceC0039sA.c();
        }
        while (true) {
            int i4 = this.c.read(bArr, i + i3, i2 - i3);
            if (i4 >= 0) {
                i3 += i4;
                if (i3 == i2) {
                    return i3;
                }
            } else {
                InterfaceC0039s interfaceC0039sA2 = a();
                if (interfaceC0039sA2 == null) {
                    this.c = null;
                    if (i3 < 1) {
                        return -1;
                    }
                    return i3;
                }
                this.c = interfaceC0039sA2.c();
            }
        }
    }
}
