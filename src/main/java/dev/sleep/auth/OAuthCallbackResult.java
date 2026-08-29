package dev.sleep.auth;
public sealed interface OAuthCallbackResult {
    record Success(String code) implements OAuthCallbackResult {}
    record Error(String error, String description) implements OAuthCallbackResult {}
    record Timeout() implements OAuthCallbackResult {}
}
