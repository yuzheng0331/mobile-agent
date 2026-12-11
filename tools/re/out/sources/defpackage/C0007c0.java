package defpackage;

import java.io.IOException;
import java.io.InputStream;

/* JADX INFO: renamed from: c0, reason: case insensitive filesystem */
/* JADX INFO: loaded from: assets/cp.dat */
public final class C0007c0 extends InputStream {
    public final A a;
    public boolean b = true;
    public int c = 0;
    public InterfaceC0009d d;
    public InputStream e;

    public C0007c0(A a) {
        this.a = a;
    }

    public final InterfaceC0009d a() throws IOException {
        A a = this.a;
        int i = a.a.read();
        InterfaceC0016g interfaceC0016gA = i < 0 ? null : a.a(i);
        if (interfaceC0016gA == null) {
            return null;
        }
        if (interfaceC0016gA instanceof InterfaceC0009d) {
            if (this.c == 0) {
                return (InterfaceC0009d) interfaceC0016gA;
            }
            throw new IOException("only the last nested bitstring can have padding");
        }
        throw new IOException("unknown object encountered: " + interfaceC0016gA.getClass());
    }

    @Override // java.io.InputStream
    public final int read() throws IOException {
        if (this.e == null) {
            if (this.b) {
                InterfaceC0009d interfaceC0009dA = a();
                this.d = interfaceC0009dA;
                if (interfaceC0009dA != null) {
                    this.b = false;
                    this.e = interfaceC0009dA.d();
                }
            }
            return -1;
        }
        while (true) {
            int i = this.e.read();
            if (i >= 0) {
                return i;
            }
            this.c = this.d.f();
            InterfaceC0009d interfaceC0009dA2 = a();
            this.d = interfaceC0009dA2;
            if (interfaceC0009dA2 == null) {
                this.e = null;
                return -1;
            }
            this.e = interfaceC0009dA2.d();
        }
    }

    @Override // java.io.InputStream
    public final int read(byte[] bArr, int i, int i2) {
        int i3 = 0;
        if (this.e == null) {
            if (!this.b) {
                return -1;
            }
            InterfaceC0009d interfaceC0009dA = a();
            this.d = interfaceC0009dA;
            if (interfaceC0009dA == null) {
                return -1;
            }
            this.b = false;
            this.e = interfaceC0009dA.d();
        }
        while (true) {
            int i4 = this.e.read(bArr, i + i3, i2 - i3);
            if (i4 >= 0) {
                i3 += i4;
                if (i3 == i2) {
                    return i3;
                }
            } else {
                this.c = this.d.f();
                InterfaceC0009d interfaceC0009dA2 = a();
                this.d = interfaceC0009dA2;
                if (interfaceC0009dA2 == null) {
                    this.e = null;
                    if (i3 < 1) {
                        return -1;
                    }
                    return i3;
                }
                this.e = interfaceC0009dA2.d();
            }
        }
    }
}
