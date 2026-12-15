# Contributing to QuickShop-Hikari

We welcome contributions to QuickShop-Hikari and appreciate your efforts to improve the project! Before getting started, please take a moment to review these guidelines to help streamline the process and ensure consistency across contributions.

## Project Structure

Below is an outline of the project structure for reference:

### Style Guidelines

QuickShop-Hikari follows the [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html). Java formatting is managed by [Spotless](https://github.com/diffplug/spotless) using Google's official [google-java-format](https://github.com/google/google-java-format) formatter, configured centrally in Gradle for all Java modules.

#### Google Java Conventions

- Use two spaces for block indentation and at least four spaces for continuation indentation.
- Follow the 100-character column limit, subject to the exceptions in the Google Java Style Guide.
- Use K&R brace placement and braces for control statements.
- Avoid wildcard imports; keep static and non-static imports in separate, alphabetically sorted groups.
- Follow Google's naming and Javadoc conventions for classes, methods, fields, and public APIs.

#### Formatting and Verification

Run the following commands from the project root before submitting a pull request:

```bash
./gradlew spotlessApply
./gradlew spotlessCheck
```

On Windows, use `gradlew.bat spotlessApply` and `gradlew.bat spotlessCheck` instead.

`spotlessApply` automatically formats Java sources, while `spotlessCheck` verifies formatting without modifying files. Formatting checks are also part of the Gradle `check` and `build` lifecycle for Java modules. The formatter does not enforce every convention in the style guide, so naming, documentation, and other non-formatting requirements remain subject to code review.

#### IntelliJ IDEA (Optional)

Install the [google-java-format plugin](https://plugins.jetbrains.com/plugin/8527-google-java-format) and enable it in `Settings` -> `google-java-format Settings`. Select Google style, not AOSP. No custom IntelliJ XML scheme is required. Gradle Spotless remains the authoritative formatting check, regardless of the IDE used.

#### Final Obsession IntelliJ Plugin (Optional)

We recommend using the **Final Obsession** plugin to ensure that all applicable local variables, and method parameters are declared `final` where appropriate. This helps maintain immutability, enhancing code safety and readability.

##### Installation:

1. In IntelliJ, go to `File` -> `Settings` -> `Plugins`.
2. Search for the plugin [Final Obsession](https://plugins.jetbrains.com/plugin/21687-final-obsession).
3. Click `Install`.
4. Restart IntelliJ to activate the plugin.

This is an additional project recommendation, not a requirement of Google Java Style.

## Contributor License Agreement (CLA)

Before submitting your first pull request, you must sign our Contributor License Agreement (CLA). This is required to ensure that we can freely use your contributions while maintaining the integrity of the project's licensing. This will pop up for your PR automatically.

## Licensing for Contributions

All new contributions to this project will be licensed under the [AGPLv3](https://www.gnu.org/licenses/agpl-3.0.html) license. By contributing, you agree that your contributions will also be licensed under this license.

## Best Practices for Branch Names

To help organize the development process, we follow specific conventions for branch names based on their purpose:

### Feature Branches
Feature branches are used for developing new features. Use the prefix `feature/` or `feat/`.

- **Example**: `feature/login-system` or `feat/payment-processing`.

### Bugfix Branches
Bugfix branches are used to fix bugs in the code. Use the prefix `bugfix/` or `fix/`.

- **Example**: `bugfix/header-styling` or `fix/form-validation`.

### Hotfix Branches
Hotfix branches are created directly from the production branch to fix critical bugs in the production environment. Use the prefix `hotfix/` or `hfix/`.

- **Example**: `hotfix/critical-security-issue` or `hfix/performance-patch`.

### Release Branches
Release branches are used to prepare for a new production release. They allow for last-minute adjustments and polishing. Use the prefix `release/`.

- **Example**: `release/v1.0.1`.

## How to Contribute

1. **Fork** the repository to your own GitHub account.
2. **Clone** the forked repository to your local machine.
3. **Create a new branch** for your changes using the branch naming guidelines above.
4. **Format and verify** your changes using `spotlessApply` and `spotlessCheck`.
5. **Commit** your changes with clear and descriptive commit messages.
6. **Push** your changes to your fork.
7. **Create a pull request** (PR) with a detailed explanation of your changes and any relevant issues.

Please ensure that your pull request is up to date with the latest version of the `main` branch before submission.

## Code Review and Merging

After submitting your pull request, one of the maintainers will review your changes. You may be asked to make adjustments or provide further clarification. Once approved, your changes will be merged into the main repository.

Thank you for your contribution!

## Resources
- [License](https://www.gnu.org/licenses/agpl-3.0.html)
- [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html)
- [google-java-format](https://github.com/google/google-java-format)
- [Spotless](https://github.com/diffplug/spotless)
