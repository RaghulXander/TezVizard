# Device profiles

Profiles live in `profiles/<brand>-<model>/profile.json` and follow the
[JSON schema](../profiles/schema.json). Record the fingerprint from the
captured build before listing packages. Use a single entry for each observed
package ID. Each entry needs a risk level, a one-line reason, and a
description of the feature or behavior affected if the package is disabled.

| Risk | Meaning |
| --- | --- |
| `safe` | A package whose role and impact have been verified on the recorded build. |
| `caution` | A package with uncertain dependencies or a documented user-facing impact. |
| `never-touch` | A package required for core operation or recovery. |

Protect system UI, input services, remote and Bluetooth services, the keyboard,
Play Store, and Google Play Services. A launcher change requires an installed
replacement that handles HOME and has been tested with the physical remote.
Use other device profiles to investigate package roles and verify each
candidate against the inventory for the actual TV.
