package org.gtst.rewritekeyboard;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.models.beta.messages.BetaContentBlock;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;

import java.time.Duration;
import java.util.stream.Collectors;

/**
 * Sends text to Claude and returns the rewritten version.
 * Plain Java (no Android imports) so it can be unit-tested on the JVM.
 */
public final class AiWriter {

    public static final String DEFAULT_MODEL = "claude-opus-5-5";

    private static final String SYSTEM_PROMPT =
            "You are a writing assistant built into a phone keyboard. "
            + "The user gives you text they are typing and an instruction. "
            + "Reply with only the rewritten text: no preamble, no quotes, no explanations. "
            + "Keep the original language of the text unless told otherwise. "
            + "Preserve names, numbers, links and emoji.";

    /** Thrown with a short, user-facing message. */
    public static final class AiException extends Exception {
        public AiException(String message, Throwable cause) { super(message, cause); }
    }

    private final AnthropicClient client;
    private final String model;

    public AiWriter(String apiKey, String model) {
        this.client = AnthropicOkHttpClient.builder()
                .apiKey(apiKey)
                .timeout(Duration.ofSeconds(60))
                .build();
        this.model = (model == null || model.isEmpty()) ? DEFAULT_MODEL : model;
    }

    /** Blocking call — run it off the UI thread. */
    public String rewrite(String text, RewriteMode mode) throws AiException {
        MessageCreateParams.Builder params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(SYSTEM_PROMPT)
                // Short rewrites don't need deep reasoning; keep the keyboard snappy.
                .outputConfig(BetaOutputConfig.builder()
                        .effort(BetaOutputConfig.Effort.LOW)
                        .build())
                .addUserMessage("Instruction: " + mode.instruction + "\n\n<text>\n" + text + "\n</text>");
        if (supportsServerFallbacks(model)) {
            // If a safety classifier declines the request, let the API retry on a fallback model.
            params.addBeta("server-side-fallback-2026-07-01").fallbacksDefault();
        }

        BetaMessage response;
        try {
            response = client.beta().messages().create(params.build());
        } catch (UnauthorizedException e) {
            throw new AiException("Invalid API key — check the keyboard settings.", e);
        } catch (RateLimitException e) {
            throw new AiException("Rate limited — try again in a moment.", e);
        } catch (AnthropicServiceException e) {
            throw new AiException("Claude API error (" + e.statusCode() + ").", e);
        } catch (AnthropicIoException e) {
            throw new AiException("Network error — check your connection.", e);
        }

        if (response.stopReason().map(r -> r.equals(BetaStopReason.REFUSAL)).orElse(false)) {
            throw new AiException("The request was declined.", null);
        }
        String out = response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining())
                .trim();
        if (out.isEmpty()) {
            throw new AiException("Empty response.", null);
        }
        return out;
    }

    static boolean supportsServerFallbacks(String model) {
        return model.equals("claude-opus-5-5") || model.equals("claude-opus-5")
                || model.equals("claude-sonnet-5-5")
                || model.equals("claude-fable-5-2") || model.equals("claude-fable-5-1");
    }
}
