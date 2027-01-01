# Contributing

This is a proof of concept, so small and focused changes work best. Open an issue before starting anything large.

## Setup

You need Docker and JDK 25. Each service is a separate Gradle project:

```bash
cd sf-chat-service && ./gradlew build
cd sf-service-discovery && ./gradlew build
```

## Pull requests

1. Branch from `main` (for example `fix/short-description`).
2. One subject per pull request.
3. For a bug, add a test that fails without the fix.
4. Write code, commits and pull requests in English, with commit subjects such as `fix: ...` or `docs: ...`.
5. Link the issue with `Fixes #N`.
