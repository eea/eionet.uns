package com.eurodyn.uns.web;

import com.eurodyn.uns.web.exceptions.EndpointCallException;
import org.apache.commons.codec.DecoderException;
import org.apache.commons.codec.binary.Hex;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Map;
import java.util.Vector;

/**
 * Reads the values that Data Dictionary and Converters send to the legacy endpoints. They arrive as a Java object
 * written with Java serialization and then hex-encoded.
 * <p>
 * Reading such a value rebuilds the objects in it, and rebuilding an object runs code of its class. So only the
 * classes the two values are made of are rebuilt, each only at its own nesting level. Any other class, a deeper
 * nesting or an oversized array stops the reading before the object is created. Strings are not checked: reading
 * one runs no code.
 */
final class LegacyParameterReader {

    /** Triples: a Vector of Vectors of Strings. One row per nesting level; a Vector keeps its items in an array. */
    private static final Class<?>[][] TRIPLES_SHAPE = {
        {Vector.class}, {Object[].class}, {Vector.class}, {Object[].class}};

    /** Filters: a Vector of Hashtables from String to String. A Hashtable also announces the size of its table. */
    private static final Class<?>[][] FILTERS_SHAPE = {
        {Vector.class}, {Object[].class}, {Hashtable.class, Map.Entry[].class}};

    /** Longest array to accept. A real value holds a few dozen items at most. */
    static final int MAX_ARRAY_LENGTH = 10_000;

    /** Most objects, and references to objects already read, to accept in one value. */
    static final int MAX_REFERENCES = 100_000;

    private LegacyParameterReader() {
    }

    /**
     * Reads the triples of a notification.
     *
     * @param hex the request parameter
     * @return a Vector whose items can only be Vectors, Strings or nulls
     * @throws EndpointCallException when the parameter is anything else than serialized triples
     */
    static Vector<?> readTriples(String hex) throws EndpointCallException {
        return read(hex, TRIPLES_SHAPE, "triples");
    }

    /**
     * Reads the filters of a subscription.
     *
     * @param hex the request parameter
     * @return a Vector whose items can only be Hashtables, Strings or nulls
     * @throws EndpointCallException when the parameter is anything else than serialized filters
     */
    static Vector<?> readFilters(String hex) throws EndpointCallException {
        return read(hex, FILTERS_SHAPE, "filters");
    }

    private static Vector<?> read(String hex, Class<?>[][] shape, String name) throws EndpointCallException {
        Object value;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(Hex.decodeHex(hex.toCharArray())))) {
            in.setObjectInputFilter(info -> check(info, shape));
            value = in.readObject();
        } catch (DecoderException | IOException | ClassNotFoundException | RuntimeException e) {
            throw new EndpointCallException("The " + name + " parameter is not valid");
        }
        if (!(value instanceof Vector)) {
            throw new EndpointCallException("The " + name + " parameter is not valid");
        }
        return (Vector<?>) value;
    }

    /**
     * Decides about one step of the reading. Java asks before it creates an object of a class or an array, and
     * for every reference to something already read (then there is no class).
     */
    private static ObjectInputFilter.Status check(ObjectInputFilter.FilterInfo info, Class<?>[][] shape) {
        long depth = info.depth();
        // Strings and references sit one level below the innermost class of the shape.
        if (depth < 1 || depth > shape.length + 1
                || info.arrayLength() > MAX_ARRAY_LENGTH || info.references() > MAX_REFERENCES) {
            return ObjectInputFilter.Status.REJECTED;
        }
        Class<?> serialClass = info.serialClass();
        if (serialClass == null) {
            return ObjectInputFilter.Status.ALLOWED;
        }
        if (depth <= shape.length && Arrays.asList(shape[(int) depth - 1]).contains(serialClass)) {
            return ObjectInputFilter.Status.ALLOWED;
        }
        return ObjectInputFilter.Status.REJECTED;
    }
}
