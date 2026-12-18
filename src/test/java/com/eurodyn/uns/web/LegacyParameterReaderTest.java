package com.eurodyn.uns.web;

import com.eurodyn.uns.web.exceptions.EndpointCallException;
import org.apache.commons.codec.binary.Hex;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Set;
import java.util.Vector;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class LegacyParameterReaderTest {

    /** Set by the classes below when Java rebuilds one of them. */
    private static boolean rebuilt;

    /** Stands for any class whose code runs while it is rebuilt. */
    private static class Callback implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        @Serial
        private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
            in.defaultReadObject();
            rebuilt = true;
        }
    }

    /** The same, hidden in a subclass of the expected class. */
    private static class CallbackVector extends Vector<Object> {
        @Serial
        private static final long serialVersionUID = 1L;

        @Serial
        private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
            in.defaultReadObject();
            rebuilt = true;
        }
    }

    @Before
    public void setUp() {
        rebuilt = false;
    }

    @Test
    public void readsTriples() throws Exception {
        Vector<Object> triples = new Vector<>();
        triples.add(triple("http://dd/events/1", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", "Data Dictionary event"));
        triples.add(triple("http://dd/events/1", "http://dd/schema.rdf#event_type", "Dataset changed"));

        assertEquals(triples, LegacyParameterReader.readTriples(hex(triples)));
    }

    @Test
    public void readsManyTriples() throws Exception {
        String subject = "http://dd/events/2";
        Vector<Object> triples = new Vector<>();
        for (int i = 0; i < 500; i++) {
            triples.add(triple(subject, "http://dd/schema.rdf#item", "value " + i));
        }

        assertEquals(triples, LegacyParameterReader.readTriples(hex(triples)));
    }

    @Test
    public void readsTriplesWithAnEmptyValue() throws Exception {
        Vector<Object> triples = new Vector<>();
        triples.add(triple("http://dd/events/3", "http://dd/schema.rdf#user", null));

        assertEquals(triples, LegacyParameterReader.readTriples(hex(triples)));
        assertEquals(new Vector<>(), LegacyParameterReader.readTriples(hex(new Vector<>())));
    }

    @Test
    public void readsFilters() throws Exception {
        String eventType = "http://dd/schema.rdf#event_type";
        Hashtable<String, String> first = new Hashtable<>();
        first.put(eventType, "Dataset changed");
        first.put("http://dd/schema.rdf#dataset", "Waste");
        Hashtable<String, String> second = new Hashtable<>();
        second.put(eventType, "New dataset");
        Vector<Object> filters = new Vector<>();
        filters.add(first);
        filters.add(second);

        assertEquals(filters, LegacyParameterReader.readFilters(hex(filters)));
        assertEquals(new Vector<>(), LegacyParameterReader.readFilters(hex(new Vector<>())));
    }

    @Test
    public void refusesAnotherClassBeforeItIsRebuilt() throws Exception {
        Vector<Object> inTriples = new Vector<>();
        inTriples.add(new Callback());
        Vector<Object> inOneTriple = new Vector<>();
        inOneTriple.add(triple("s", "p", new Callback()));
        Hashtable<String, Object> filter = new Hashtable<>();
        filter.put("property", new Callback());
        Vector<Object> inOneFilter = new Vector<>();
        inOneFilter.add(filter);

        for (Object value : new Object[] {new Callback(), new CallbackVector(), inTriples, inOneTriple, inOneFilter}) {
            assertRefused(value);
        }
        assertFalse("the class was rebuilt", rebuilt);
    }

    @Test
    public void refusesOtherJavaClasses() throws Exception {
        HashMap<String, String> map = new HashMap<>();
        map.put("not", "a Vector");
        Vector<Object> withNumber = new Vector<>();
        withNumber.add(triple("s", "p", 42));

        assertRefused(map);
        assertRefused(new HashSet<>());
        assertRefused(new java.util.ArrayList<>());
        assertRefused(withNumber);
        assertRefused(new String[] {"a"});
        assertRefused("only a string");
    }

    /** Without the check Java would work on this value for a very long time. */
    @Test(timeout = 5000)
    public void refusesNestedSetsAtOnce() throws Exception {
        Set<Object> root = new HashSet<>();
        Set<Object> s1 = root;
        Set<Object> s2 = new HashSet<>();
        for (int i = 0; i < 60; i++) {
            Set<Object> t1 = new HashSet<>();
            Set<Object> t2 = new HashSet<>();
            t1.add("x");
            s1.add(t1);
            s1.add(t2);
            s2.add(t1);
            s2.add(t2);
            s1 = t1;
            s2 = t2;
        }
        Vector<Object> inTriples = new Vector<>();
        inTriples.add(root);

        assertRefused(root);
        assertRefused(inTriples);
    }

    @Test
    public void refusesAClassAtTheWrongLevel() throws Exception {
        Vector<Object> filters = new Vector<>();
        filters.add(new Hashtable<String, String>());
        Vector<Object> tooDeep = new Vector<>();
        tooDeep.add(triple("s", "p", triple("a", "b", "c")));
        Vector<Object> vectorAsKey = new Vector<>();
        Hashtable<Object, String> filter = new Hashtable<>();
        filter.put(triple("a", "b", "c"), "value");
        vectorAsKey.add(filter);
        Vector<Object> tableInTable = new Vector<>();
        Hashtable<String, Object> outer = new Hashtable<>();
        outer.put("property", new Hashtable<String, String>());
        tableInTable.add(outer);

        assertRefused(LegacyParameterReader::readTriples, filters);
        assertRefused(LegacyParameterReader::readTriples, tooDeep);
        assertRefused(LegacyParameterReader::readFilters, tooDeep);
        assertRefused(LegacyParameterReader::readFilters, vectorAsKey);
        assertRefused(LegacyParameterReader::readFilters, tableInTable);
    }

    @Test
    public void refusesAnOversizedArray() throws Exception {
        Vector<Object> allowed = new Vector<>(LegacyParameterReader.MAX_ARRAY_LENGTH);
        Vector<Object> tooLong = new Vector<>(LegacyParameterReader.MAX_ARRAY_LENGTH + 1);

        assertEquals(allowed, LegacyParameterReader.readTriples(hex(allowed)));
        assertRefused(tooLong);
    }

    @Test
    public void refusesWhatIsNotASerializedValue() throws Exception {
        String triples = hex(new Vector<>(java.util.Collections.singletonList(triple("s", "p", "o"))));

        for (String parameter : new String[] {"", "zz", "abc", "00", "aced0005", triples.substring(0, triples.length() - 8)}) {
            try {
                LegacyParameterReader.readTriples(parameter);
                fail("accepted: " + parameter);
            } catch (EndpointCallException expected) {
                assertEquals("The triples parameter is not valid", expected.getMessage());
            }
        }
    }

    private interface Reader {
        void read(String hex) throws EndpointCallException;
    }

    /** Refused as triples and as filters. */
    private static void assertRefused(Object value) throws IOException {
        assertRefused(LegacyParameterReader::readTriples, value);
        assertRefused(LegacyParameterReader::readFilters, value);
    }

    private static void assertRefused(Reader reader, Object value) throws IOException {
        try {
            reader.read(hex(value));
            fail("accepted: " + value.getClass().getName());
        } catch (EndpointCallException expected) {
            assertTrue(expected.getMessage().endsWith("parameter is not valid"));
        }
    }

    private static Vector<Object> triple(Object subject, Object predicate, Object object) {
        Vector<Object> triple = new Vector<>();
        triple.add(subject);
        triple.add(predicate);
        triple.add(object);
        return triple;
    }

    private static String hex(Object value) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(out)) {
            stream.writeObject(value);
        }
        return new String(Hex.encodeHex(out.toByteArray()));
    }
}
