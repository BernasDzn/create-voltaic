# Releasing a version

1. Set `mod_version` in `gradle.properties`, for example `1.1.0`.
2. Give it a section in `CHANGELOG.md`: `## 1.1.0`, and below it what a player notices.
3. Push to `main` and wait until the build is green. Play the **playtest** jar once: it is what will be published.
4. Tag that commit and push the tag:

   ```sh
   git tag -s v1.1.0 -m "Create: Voltaic 1.1.0"
   git push origin v1.1.0
   ```

   Or [publish a release](https://github.com/BernasDzn/create-voltaic/releases/new) with a new tag of that name on GitHub's page: the jar and the text are added to it by the same job.

5. Then set `mod_version` to the next version, so that playtest builds don't carry the number of the one just published.

The [build workflow](../.github/workflows/build.yml) checks that the tag, `mod_version` and the changelog agree, runs the solver tests, builds the jar, and publishes it on GitHub as the latest release. A red check publishes nothing. The in-game tests don't run there: run `./gradlew :mod:runGameTestServer` yourself first.

## CurseForge

With these two in the repository's *Settings, Secrets and variables, Actions*, the same run uploads the jar to CurseForge:

| | Name | What |
|---|---|---|
| Variable | `CURSEFORGE_PROJECT_ID` | The number in *About Project* on the project's page |
| Secret | `CURSEFORGE_TOKEN` | A token from https://authors.curseforge.com/#/settings/api-tokens |

Without the variable the job is skipped. The very first file is uploaded by hand, as the last step of creating the project, so set the variable after that.

A version with `-alpha` or `-beta` behind it gets that release type on CurseForge, any other is a *Release*. To see what would be sent: `python3 .github/release.py metadata v1.1.0`.
