Help me set up a CI pipeline that uses `bruh`, the Build Bruh command-line client, so my builds and deployments are recorded in Build Bruh.

- **Project:** {{project}}
- **CI system:** {{ci}}

## How to work

- Use real names from my Team: call `list_projects` for projects and branches, `list_servers` for servers and `list_build_set_names` for build sets. Never invent a name.
- Ask me which of the steps below I want in the pipeline before you write it, then write it for my CI system in that system's own syntax.
- For anything not covered here, check `bruh <command> --help`. Never invent a flag.

## Steps

1. **Install:** `go install github.com/esistegalaber/build-bruh-cli/cmd/bruh@<version>`, with a pinned version: a release tag (`vX.Y.Z`), not `latest` or `main`.
2. **Config:** every command needs two environment variables.
   - `BRUH_URL`: the root URL of the Build Bruh instance, e.g. `https://bruh.example.com`.
   - `BRUH_TOKEN`: my Team's token, from the Tokens page of the Build Bruh UI. Store it as a CI secret and pass it to the job from there. Never write it into the pipeline file, and never print it.
3. **Build number (optional):** `N=$(bruh build-number next --project <project> --branch <branch>)` draws the next number for a project and branch. Skip it and use the CI's own run number instead if I prefer.
4. **Register the build** when it is built:
   `ID=$(bruh build register --project <project> --branch <branch> --build-number "$N" --data git.sha=<commit>)`
   It prints the new build's id. `--data key=value` is repeatable, and a dot in the key nests (`git.sha`).
5. **After checks, merge data into the build:** `bruh build merge-data --id "$ID" --data qa=passed`.
6. **Record a deployment** after deploying: resolve a build set and record what it resolved to:
   `bruh build-set resolve --name <build set> -o json | bruh deployment record --server <server> --builds-from -`
   Or name builds with `--build-id <id>` (repeatable). Add `--require-all` to fail when a build is missing instead of only warning.
7. **After the deployment tests, merge data into the deployed builds:** `bruh deployment merge-data --server <server> --data qa=passed`.
8. **Exit codes:** `0` is success. `3` means unavailable (connection, timeout, a 5xx): a retry of the step is worth it. `1` (the API refused) and `2` (bad flags or configuration, e.g. no token) fail the job; a retry doesn't help.
