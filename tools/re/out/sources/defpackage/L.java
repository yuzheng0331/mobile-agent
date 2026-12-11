package defpackage;

import java.util.Enumeration;
import java.util.Hashtable;

/* JADX INFO: loaded from: assets/cp.dat */
public final class L extends D {
    public static final Hashtable b;
    public static final Hashtable c;
    public static final L d;
    public final Hashtable a;

    static {
        C0036q c0036qA = K.a("2.5.4.6");
        C0036q c0036qA2 = K.a("2.5.4.10");
        C0036q c0036qA3 = K.a("2.5.4.11");
        C0036q c0036qA4 = K.a("2.5.4.12");
        C0036q c0036qA5 = K.a("2.5.4.3");
        new C0036q("2.5.4.5").u();
        C0036q c0036qU = new C0036q("2.5.4.9").u();
        C0036q c0036qA6 = K.a("2.5.4.5");
        C0036q c0036qA7 = K.a("2.5.4.7");
        C0036q c0036qA8 = K.a("2.5.4.8");
        C0036q c0036qA9 = K.a("2.5.4.4");
        C0036q c0036qA10 = K.a("2.5.4.42");
        C0036q c0036qA11 = K.a("2.5.4.43");
        C0036q c0036qA12 = K.a("2.5.4.44");
        C0036q c0036qA13 = K.a("2.5.4.45");
        C0036q c0036qA14 = K.a("2.5.4.13");
        C0036q c0036qA15 = K.a("2.5.4.15");
        C0036q c0036qA16 = K.a("2.5.4.17");
        C0036q c0036qA17 = K.a("2.5.4.46");
        C0036q c0036qA18 = K.a("2.5.4.65");
        C0036q c0036qA19 = K.a("2.5.4.72");
        C0036q c0036qA20 = K.a("1.3.6.1.5.5.7.9.1");
        C0036q c0036qA21 = K.a("1.3.6.1.5.5.7.9.2");
        C0036q c0036qA22 = K.a("1.3.6.1.5.5.7.9.3");
        C0036q c0036qA23 = K.a("1.3.6.1.5.5.7.9.4");
        C0036q c0036qA24 = K.a("1.3.6.1.5.5.7.9.5");
        C0036q c0036qA25 = K.a("1.3.36.8.3.14");
        C0036q c0036qA26 = K.a("2.5.4.16");
        new C0036q("2.5.4.54").u();
        C0036q c0036q = C1.a;
        C0036q c0036q2 = C1.b;
        C0036q c0036q3 = C1.c;
        C0036q c0036q4 = l1.s;
        C0036q c0036q5 = l1.t;
        C0036q c0036q6 = l1.u;
        C0036q c0036q7 = new C0036q("0.9.2342.19200300.100.1.25");
        C0036q c0036q8 = new C0036q("0.9.2342.19200300.100.1.1");
        Hashtable hashtable = new Hashtable();
        b = hashtable;
        Hashtable hashtable2 = new Hashtable();
        c = hashtable2;
        hashtable.put(c0036qA, "C");
        hashtable.put(c0036qA2, "O");
        hashtable.put(c0036qA4, "T");
        hashtable.put(c0036qA3, "OU");
        hashtable.put(c0036qA5, "CN");
        hashtable.put(c0036qA7, "L");
        hashtable.put(c0036qA8, "ST");
        hashtable.put(c0036qA6, "SERIALNUMBER");
        hashtable.put(c0036q4, "E");
        hashtable.put(c0036q7, "DC");
        hashtable.put(c0036q8, "UID");
        hashtable.put(c0036qU, "STREET");
        hashtable.put(c0036qA9, "SURNAME");
        hashtable.put(c0036qA10, "GIVENNAME");
        hashtable.put(c0036qA11, "INITIALS");
        hashtable.put(c0036qA12, "GENERATION");
        hashtable.put(c0036qA14, "DESCRIPTION");
        hashtable.put(c0036qA19, "ROLE");
        hashtable.put(c0036q6, "unstructuredAddress");
        hashtable.put(c0036q5, "unstructuredName");
        hashtable.put(c0036qA13, "UniqueIdentifier");
        hashtable.put(c0036qA17, "DN");
        hashtable.put(c0036qA18, "Pseudonym");
        hashtable.put(c0036qA26, "PostalAddress");
        hashtable.put(c0036qA25, "NameAtBirth");
        hashtable.put(c0036qA23, "CountryOfCitizenship");
        hashtable.put(c0036qA24, "CountryOfResidence");
        hashtable.put(c0036qA22, "Gender");
        hashtable.put(c0036qA21, "PlaceOfBirth");
        hashtable.put(c0036qA20, "DateOfBirth");
        hashtable.put(c0036qA16, "PostalCode");
        hashtable.put(c0036qA15, "BusinessCategory");
        hashtable.put(c0036q, "TelephoneNumber");
        hashtable.put(c0036q2, "Name");
        hashtable.put(c0036q3, "organizationIdentifier");
        hashtable2.put("c", c0036qA);
        hashtable2.put("o", c0036qA2);
        hashtable2.put("t", c0036qA4);
        hashtable2.put("ou", c0036qA3);
        hashtable2.put("cn", c0036qA5);
        hashtable2.put("l", c0036qA7);
        hashtable2.put("st", c0036qA8);
        hashtable2.put("sn", c0036qA9);
        hashtable2.put("serialnumber", c0036qA6);
        hashtable2.put("street", c0036qU);
        hashtable2.put("emailaddress", c0036q4);
        hashtable2.put("dc", c0036q7);
        hashtable2.put("e", c0036q4);
        hashtable2.put("uid", c0036q8);
        hashtable2.put("surname", c0036qA9);
        hashtable2.put("givenname", c0036qA10);
        hashtable2.put("initials", c0036qA11);
        hashtable2.put("generation", c0036qA12);
        hashtable2.put("description", c0036qA14);
        hashtable2.put("role", c0036qA19);
        hashtable2.put("unstructuredaddress", c0036q6);
        hashtable2.put("unstructuredname", c0036q5);
        hashtable2.put("uniqueidentifier", c0036qA13);
        hashtable2.put("dn", c0036qA17);
        hashtable2.put("pseudonym", c0036qA18);
        hashtable2.put("postaladdress", c0036qA26);
        hashtable2.put("nameatbirth", c0036qA25);
        hashtable2.put("countryofcitizenship", c0036qA23);
        hashtable2.put("countryofresidence", c0036qA24);
        hashtable2.put("gender", c0036qA22);
        hashtable2.put("placeofbirth", c0036qA21);
        hashtable2.put("dateofbirth", c0036qA20);
        hashtable2.put("postalcode", c0036qA16);
        hashtable2.put("businesscategory", c0036qA15);
        hashtable2.put("telephonenumber", c0036q);
        hashtable2.put("name", c0036q2);
        hashtable2.put("organizationidentifier", c0036q3);
        d = new L();
    }

    public L() {
        Hashtable hashtable = b;
        Hashtable hashtable2 = new Hashtable();
        Enumeration enumerationKeys = hashtable.keys();
        while (enumerationKeys.hasMoreElements()) {
            Object objNextElement = enumerationKeys.nextElement();
            hashtable2.put(objNextElement, hashtable.get(objNextElement));
        }
        this.a = hashtable2;
        Hashtable hashtable3 = c;
        Hashtable hashtable4 = new Hashtable();
        Enumeration enumerationKeys2 = hashtable3.keys();
        while (enumerationKeys2.hasMoreElements()) {
            Object objNextElement2 = enumerationKeys2.nextElement();
            hashtable4.put(objNextElement2, hashtable3.get(objNextElement2));
        }
    }
}
