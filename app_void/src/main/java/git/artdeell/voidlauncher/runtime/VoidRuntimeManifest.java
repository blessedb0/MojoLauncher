package git.artdeell.voidlauncher.runtime;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Immutable metadata parsed from the candidate VOID Java runtime manifest schema v1.
 *
 * <p>This class deliberately does not authenticate the manifest or its archives. Signature
 * format, signing algorithm, key ownership, trust migration and replay policy are protocol-level
 * decisions and remain the responsibility of a separately approved integration layer.</p>
 *
 * <p>Schema v1 is limited to the currently app-managed Java 17, 21 and 25 runtimes. Java 8 is
 * still packaged through a separate build-time path and is intentionally not represented here.</p>
 */
public final class VoidRuntimeManifest {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    private static final int MAX_DOCUMENT_CHARS = 64 * 1024;
    private static final int MAX_JSON_DEPTH = 12;
    private static final int MAX_JSON_NODES = 256;
    private static final int MAX_STRING_CHARS = 512;
    private static final Set<Integer> SUPPORTED_JAVA_MAJORS = Collections.unmodifiableSet(
            new HashSet<Integer>(Arrays.asList(17, 21, 25)));
    private static final Set<String> SUPPORTED_ARCHITECTURES = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("arm64", "arm", "x86_64", "x86")));
    private static final Set<String> ROOT_KEYS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList(
                    "schemaVersion", "javaMajor", "releaseSequence", "architecture", "artifacts")));
    private static final Set<String> ARTIFACT_KEYS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("fileName", "sizeBytes", "sha256")));

    public final int schemaVersion;
    public final int javaMajor;
    public final long releaseSequence;
    public final String architecture;
    /** Exactly the universal and current-architecture archives, keyed by safe filename. */
    public final Map<String, Artifact> artifacts;

    private VoidRuntimeManifest(int javaMajor, long releaseSequence, String architecture,
                                Map<String, Artifact> artifacts) {
        this.schemaVersion = CURRENT_SCHEMA_VERSION;
        this.javaMajor = javaMajor;
        this.releaseSequence = releaseSequence;
        this.architecture = architecture;
        this.artifacts = Collections.unmodifiableMap(
                new LinkedHashMap<String, Artifact>(artifacts));
    }

    /**
     * Parses a UTF-8 encoded manifest. Malformed or unmappable byte sequences are rejected.
     *
     * @throws IllegalArgumentException when the document is malformed or violates schema v1
     */
    public static VoidRuntimeManifest parse(byte[] utf8) {
        if (utf8 == null) throw invalid("Manifest bytes are missing");
        if (utf8.length == 0 || utf8.length > MAX_DOCUMENT_CHARS) {
            throw invalid("Manifest byte length is outside the allowed range");
        }

        final CharBuffer decoded;
        try {
            decoded = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(utf8));
        } catch (CharacterCodingException e) {
            throw invalid("Manifest is not valid UTF-8", e);
        }
        return parse(decoded.toString());
    }

    /**
     * Parses a JSON document using the candidate schema v1. Unknown fields are rejected so a
     * future schema cannot accidentally be interpreted using v1 semantics.
     *
     * @throws IllegalArgumentException when the document is malformed or violates schema v1
     */
    public static VoidRuntimeManifest parse(String json) {
        if (json == null) throw invalid("Manifest text is missing");
        if (json.length() == 0 || json.length() > MAX_DOCUMENT_CHARS) {
            throw invalid("Manifest text length is outside the allowed range");
        }

        Object parsed = new JsonParser(json).parseDocument();
        Map<String, Object> root = requireObject(parsed, "manifest");
        requireExactKeys(root, ROOT_KEYS, "manifest");

        int schemaVersion = readPositiveInt(root.get("schemaVersion"), "schemaVersion");
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw invalid("Unsupported manifest schemaVersion: " + schemaVersion);
        }

        int javaMajor = readPositiveInt(root.get("javaMajor"), "javaMajor");
        if (!SUPPORTED_JAVA_MAJORS.contains(javaMajor)) {
            throw invalid("Unsupported Java runtime major: " + javaMajor);
        }

        long releaseSequence = readPositiveLong(root.get("releaseSequence"), "releaseSequence");

        String architecture = requireString(root.get("architecture"), "architecture");
        if (!SUPPORTED_ARCHITECTURES.contains(architecture)) {
            throw invalid("Unsupported runtime architecture: " + architecture);
        }

        List<Object> artifactValues = requireArray(root.get("artifacts"), "artifacts");
        if (artifactValues.size() != 2) {
            throw invalid("Manifest must contain exactly two runtime artifacts");
        }

        String platformArchive = "bin-" + architecture + ".tar.xz";
        Map<String, Artifact> artifacts = new LinkedHashMap<String, Artifact>();
        for (Object value : artifactValues) {
            Map<String, Object> artifactObject = requireObject(value, "artifact");
            requireExactKeys(artifactObject, ARTIFACT_KEYS, "artifact");

            String fileName = requireString(artifactObject.get("fileName"), "artifact.fileName");
            validateSafeFileName(fileName);
            if (!"universal.tar.xz".equals(fileName) && !platformArchive.equals(fileName)) {
                throw invalid("Unexpected archive filename for architecture " + architecture
                        + ": " + fileName);
            }
            if (artifacts.containsKey(fileName)) {
                throw invalid("Duplicate runtime artifact: " + fileName);
            }

            long sizeBytes = readPositiveLong(artifactObject.get("sizeBytes"),
                    "artifact.sizeBytes");
            String sha256 = requireString(artifactObject.get("sha256"), "artifact.sha256");
            if (!isSha256(sha256)) {
                throw invalid("artifact.sha256 must contain exactly 64 hexadecimal characters");
            }

            artifacts.put(fileName, new Artifact(fileName, sizeBytes,
                    sha256.toLowerCase(Locale.ROOT)));
        }

        if (!artifacts.containsKey("universal.tar.xz") || !artifacts.containsKey(platformArchive)) {
            throw invalid("Manifest is missing the universal or architecture-specific archive");
        }

        return new VoidRuntimeManifest(javaMajor, releaseSequence, architecture, artifacts);
    }

    /** Returns the archive metadata for an exact filename, or null when it is not present. */
    public Artifact getArtifact(String fileName) {
        return artifacts.get(fileName);
    }

    /**
     * Compares observed downloaded metadata with the manifest entry. This is an integrity
     * comparison only; callers must calculate the digest from the actual archive bytes.
     */
    public boolean matchesArtifact(String fileName, long observedSizeBytes, String observedSha256) {
        Artifact expected = artifacts.get(fileName);
        return expected != null && expected.sizeBytes == observedSizeBytes
                && isSha256(observedSha256)
                && expected.sha256.equals(observedSha256.toLowerCase(Locale.ROOT));
    }

    private static void validateSafeFileName(String fileName) {
        if (fileName.length() == 0 || fileName.length() > 128
                || fileName.indexOf('/') >= 0 || fileName.indexOf('\\') >= 0
                || fileName.indexOf(':') >= 0 || fileName.indexOf('\0') >= 0
                || fileName.indexOf('%') >= 0 || fileName.startsWith(".")) {
            throw invalid("Unsafe runtime archive filename");
        }
    }

    private static boolean isSha256(String value) {
        if (value == null || value.length() != 64) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F'))) return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> requireObject(Object value, String field) {
        if (!(value instanceof Map)) throw invalid(field + " must be a JSON object");
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> requireArray(Object value, String field) {
        if (!(value instanceof List)) throw invalid(field + " must be a JSON array");
        return (List<Object>) value;
    }

    private static String requireString(Object value, String field) {
        if (!(value instanceof String)) throw invalid(field + " must be a JSON string");
        return (String) value;
    }

    private static void requireExactKeys(Map<String, Object> object, Set<String> expected,
                                         String field) {
        if (!object.keySet().equals(expected)) {
            throw invalid(field + " contains missing or unsupported fields");
        }
    }

    private static int readPositiveInt(Object value, String field) {
        long number = readPositiveLong(value, field);
        if (number > Integer.MAX_VALUE) throw invalid(field + " is too large");
        return (int) number;
    }

    private static long readPositiveLong(Object value, String field) {
        if (!(value instanceof JsonNumber)) {
            throw invalid(field + " must be an integer JSON number");
        }
        String token = ((JsonNumber) value).value;
        if (token.indexOf('.') >= 0 || token.indexOf('e') >= 0 || token.indexOf('E') >= 0) {
            throw invalid(field + " must be an integer JSON number");
        }
        final long number;
        try {
            number = Long.parseLong(token);
        } catch (NumberFormatException e) {
            throw invalid(field + " is outside the supported integer range", e);
        }
        if (number <= 0) throw invalid(field + " must be greater than zero");
        return number;
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }

    private static IllegalArgumentException invalid(String message, Throwable cause) {
        return new IllegalArgumentException(message, cause);
    }

    /** Immutable metadata for one archive referenced by a runtime manifest. */
    public static final class Artifact {
        public final String fileName;
        public final long sizeBytes;
        public final String sha256;

        private Artifact(String fileName, long sizeBytes, String sha256) {
            this.fileName = fileName;
            this.sizeBytes = sizeBytes;
            this.sha256 = sha256;
        }
    }

    private static final class JsonNumber {
        final String value;
        JsonNumber(String value) { this.value = value; }
    }

    /** Small bounded JSON reader that rejects duplicate object keys and non-JSON extensions. */
    private static final class JsonParser {
        private final String input;
        private int position;
        private int nodeCount;

        JsonParser(String input) { this.input = input; }

        Object parseDocument() {
            skipWhitespace();
            Object value = parseValue(0);
            skipWhitespace();
            if (position != input.length()) throw error("Trailing content after JSON value");
            return value;
        }

        private Object parseValue(int depth) {
            if (depth > MAX_JSON_DEPTH) throw error("JSON nesting is too deep");
            if (++nodeCount > MAX_JSON_NODES) throw error("JSON contains too many values");
            skipWhitespace();
            if (position >= input.length()) throw error("Unexpected end of JSON input");

            char current = input.charAt(position);
            if (current == '{') return parseObject(depth + 1);
            if (current == '[') return parseArray(depth + 1);
            if (current == '"') return parseString();
            if (current == 't') return parseLiteral("true", Boolean.TRUE);
            if (current == 'f') return parseLiteral("false", Boolean.FALSE);
            if (current == 'n') return parseLiteral("null", null);
            if (current == '-' || (current >= '0' && current <= '9')) return parseNumber();
            throw error("Unexpected character in JSON input");
        }

        private Map<String, Object> parseObject(int depth) {
            expect('{');
            skipWhitespace();
            Map<String, Object> values = new LinkedHashMap<String, Object>();
            if (consume('}')) return values;

            while (true) {
                skipWhitespace();
                if (position >= input.length() || input.charAt(position) != '"') {
                    throw error("JSON object key must be a string");
                }
                String key = parseString();
                if (values.containsKey(key)) throw error("Duplicate JSON object key: " + key);
                skipWhitespace();
                expect(':');
                Object value = parseValue(depth);
                values.put(key, value);
                skipWhitespace();
                if (consume('}')) return values;
                expect(',');
            }
        }

        private List<Object> parseArray(int depth) {
            expect('[');
            skipWhitespace();
            List<Object> values = new ArrayList<Object>();
            if (consume(']')) return values;
            while (true) {
                values.add(parseValue(depth));
                skipWhitespace();
                if (consume(']')) return values;
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder value = new StringBuilder();
            while (position < input.length()) {
                char current = input.charAt(position++);
                if (current == '"') {
                    validateSurrogates(value);
                    return value.toString();
                }
                if (current < 0x20) throw error("Unescaped control character in JSON string");
                if (current == '\\') {
                    if (position >= input.length()) throw error("Incomplete JSON escape sequence");
                    char escaped = input.charAt(position++);
                    switch (escaped) {
                        case '"': value.append('"'); break;
                        case '\\': value.append('\\'); break;
                        case '/': value.append('/'); break;
                        case 'b': value.append('\b'); break;
                        case 'f': value.append('\f'); break;
                        case 'n': value.append('\n'); break;
                        case 'r': value.append('\r'); break;
                        case 't': value.append('\t'); break;
                        case 'u': value.append(readUnicodeEscape()); break;
                        default: throw error("Invalid JSON escape sequence");
                    }
                } else {
                    value.append(current);
                }
                if (value.length() > MAX_STRING_CHARS) throw error("JSON string is too long");
            }
            throw error("Unterminated JSON string");
        }

        private char readUnicodeEscape() {
            if (position + 4 > input.length()) throw error("Incomplete Unicode escape");
            int value = 0;
            for (int i = 0; i < 4; i++) {
                char c = input.charAt(position++);
                int digit;
                if (c >= '0' && c <= '9') digit = c - '0';
                else if (c >= 'a' && c <= 'f') digit = c - 'a' + 10;
                else if (c >= 'A' && c <= 'F') digit = c - 'A' + 10;
                else throw error("Invalid Unicode escape");
                value = (value << 4) | digit;
            }
            return (char) value;
        }

        private void validateSurrogates(StringBuilder value) {
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (Character.isHighSurrogate(c)) {
                    if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) {
                        throw error("Unpaired high surrogate in JSON string");
                    }
                    i++;
                } else if (Character.isLowSurrogate(c)) {
                    throw error("Unpaired low surrogate in JSON string");
                }
            }
        }

        private JsonNumber parseNumber() {
            int start = position;
            consume('-');
            if (consume('0')) {
                if (position < input.length() && isDigit(input.charAt(position))) {
                    throw error("Leading zero in JSON number");
                }
            } else {
                requireDigitOneToNine();
                while (position < input.length() && isDigit(input.charAt(position))) position++;
            }
            if (consume('.')) {
                if (position >= input.length() || !isDigit(input.charAt(position))) {
                    throw error("Fraction requires at least one digit");
                }
                while (position < input.length() && isDigit(input.charAt(position))) position++;
            }
            if (position < input.length()
                    && (input.charAt(position) == 'e' || input.charAt(position) == 'E')) {
                position++;
                if (position < input.length()
                        && (input.charAt(position) == '+' || input.charAt(position) == '-')) {
                    position++;
                }
                if (position >= input.length() || !isDigit(input.charAt(position))) {
                    throw error("Exponent requires at least one digit");
                }
                while (position < input.length() && isDigit(input.charAt(position))) position++;
            }
            return new JsonNumber(input.substring(start, position));
        }

        private Object parseLiteral(String literal, Object value) {
            if (!input.regionMatches(position, literal, 0, literal.length())) {
                throw error("Invalid JSON literal");
            }
            position += literal.length();
            return value;
        }

        private void requireDigitOneToNine() {
            if (position >= input.length()) throw error("Expected JSON number");
            char c = input.charAt(position);
            if (c < '1' || c > '9') throw error("Invalid JSON number");
            position++;
        }

        private static boolean isDigit(char c) { return c >= '0' && c <= '9'; }

        private void skipWhitespace() {
            while (position < input.length()) {
                char c = input.charAt(position);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') position++;
                else return;
            }
        }

        private boolean consume(char expected) {
            if (position < input.length() && input.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!consume(expected)) throw error("Expected '" + expected + "'");
        }

        private IllegalArgumentException error(String message) {
            return invalid(message + " at character " + position);
        }
    }
}
