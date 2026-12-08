package com.egalaber.buildbruh.mcp;

/** An API call was about to leave without the current request's {@code Authorization} header. */
public class MissingAuthorizationException extends IllegalStateException {

    public MissingAuthorizationException() {
        super("No Authorization header on the current request to forward to the Build Bruh API");
    }
}
