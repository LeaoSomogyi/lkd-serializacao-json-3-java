package br.com.leaosomogyi.lkd.serializacaojson.json;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidTypeIdException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

/**
 * Peça 3: traduz a exceção do Jackson 3 em {@code reason} + {@code property}.
 * <p>
 * <b>No Spring a exceção tem TIPO</b>: o {@code HttpMessageNotReadableException} do MVC carrega a exceção
 * original do Jackson na cadeia de causas, e cada problema tem a sua classe:
 * <ul>
 *   <li>{@link UnrecognizedPropertyException} → {@code unknown-property} ({@code getPropertyName()} dá o nome);</li>
 *   <li>{@link InvalidTypeIdException} → {@code unknown-type} (discriminador desconhecido OU ausente);</li>
 *   <li>propriedade duplicada → {@code duplicate-property}. Exceção: esta NÃO tem classe própria. Quem detecta é
 *       o parser ({@code StreamReadFeature.STRICT_DUPLICATE_DETECTION}), que lança um
 *       {@code tools.jackson.core.exc.StreamReadException} genérico; a classificação depende do TEXTO
 *       ("Duplicate ..."). O nome da propriedade sai da mensagem por regex, quando dá;</li>
 *   <li>qualquer outra coisa (JSON quebrado, tipo errado...) → {@code malformed}.</li>
 * </ul>
 * No .NET é o contrário: o input formatter converte a {@code JsonException} em TEXTO no {@code ModelState},
 * e lá a classificação inteira é por mensagem.
 */
public final class JsonErrorClassifier {

    /** "Duplicate Object property \"name\"" (Jackson 3) ou "Duplicate field 'name'" (Jackson 2). */
    private static final Pattern DUPLICATE_NAME = Pattern.compile("(?i)duplicate[^'\"]*['\"]([^'\"]+)['\"]");

    private JsonErrorClassifier() {
    }

    /** Resultado: {@code property} é {@code null} quando não dá para extrair. */
    public record Classification(InvalidJsonReason reason, String property) {
    }

    public static Classification classify(Throwable error) {
        // 1ª passada: exceções com tipo (as mais específicas ganham, em qualquer ponto da cadeia)
        for (Throwable t = error; t != null; t = nextCause(t)) {
            if (t instanceof UnrecognizedPropertyException unrecognized) {
                return new Classification(InvalidJsonReason.UNKNOWN_PROPERTY, unrecognized.getPropertyName());
            }
            if (t instanceof InvalidTypeIdException) {
                return new Classification(InvalidJsonReason.UNKNOWN_TYPE, null);
            }
        }
        // 2ª passada: duplicada só se reconhece pelo texto da exceção do parser
        for (Throwable t = error; t != null; t = nextCause(t)) {
            if (t instanceof JacksonException jackson) {
                String message = jackson.getMessage();
                if (message != null && message.toLowerCase(Locale.ROOT).contains("duplicate")) {
                    Matcher m = DUPLICATE_NAME.matcher(message);
                    return new Classification(InvalidJsonReason.DUPLICATE_PROPERTY, m.find() ? m.group(1) : null);
                }
            }
        }
        return new Classification(InvalidJsonReason.MALFORMED, null);
    }

    private static Throwable nextCause(Throwable t) {
        Throwable cause = t.getCause();
        return cause == t ? null : cause;
    }
}
