# Passbird

[![build](https://github.com/christianpflugradt/Passbird/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/christianpflugradt/Passbird/actions/workflows/ci.yml) [![release](https://img.shields.io/github/v/release/christianpflugradt/Passbird?display_name=tag&sort=semver)](https://github.com/christianpflugradt/Passbird/releases) [![license](https://img.shields.io/badge/license-Apache%202.0-3949ab.svg)](https://opensource.org/licenses/Apache-2.0)

[![tests](https://christianpflugradt.github.io/badges-and-stuff/passbird/tests.svg)](https://christianpflugradt.github.io/badges-and-stuff/) [![branch coverage](https://christianpflugradt.github.io/badges-and-stuff/passbird/branch-coverage.svg)](https://christianpflugradt.github.io/badges-and-stuff/) [![instr. coverage](https://christianpflugradt.github.io/badges-and-stuff/passbird/instruction-coverage.svg)](https://christianpflugradt.github.io/badges-and-stuff/) [![LOC](https://christianpflugradt.github.io/badges-and-stuff/passbird/loc.svg)](https://christianpflugradt.github.io/badges-and-stuff/)

* [Agentic AI Disclaimer](#agentic-ai-disclaimer)
* [Getting started](#getting-started)
    + [Downloading Passbird](#downloading-passbird)
    + [Running Passbird](#running-passbird)
    + [Setup](#setup)
    + [Tutorial: Your first Password](#tutorial-your-first-password)
* [Configuration](#configuration)
    + [Custom Password Configuration](#custom-password-configuration)
* [Usage](#usage)
    + [General Usage](#general-usage)
    + [Nests](#nests)
    + [Proteins](#proteins)
    + [Yolks](#yolks)
    + [Favorites](#favorites)
    + [Memory](#memory)
    + [Use](#use)
    + [Custom Passwords](#custom-passwords)
* [Development](#development)
    + [Dependency Verification](#dependency-verification)
    + [Commit Messages](#commit-messages)
* [Frequently Asked Questions](#frequently-asked-questions)

Passbird is a lightweight, terminal-based password manager built in Kotlin. It operates entirely offline, securing your passwords with AES-GCM encryption and storing the encryption key in a PKCS12 Java KeyStore.

Unsure if Passbird suits your needs? Consult the [FAQ](#frequently-asked-questions) for guidance.

## Agentic AI Disclaimer

Starting with Passbird 6.0.0, Passbird is developed with the help of agentic AI.

Passbird remains dedicated to offline-first, security-conscious development, and AI-assisted changes are reviewed closely before every release. The same care is taken as before, but some users may reasonably prefer to stay on Passbird 5.x.x because AI is now part of the development process.

If that is your preference, continuing to use 5.x.x is a valid choice.

## Getting started

### Downloading Passbird

Download the latest version of Passbird [from GitHub Releases](https://github.com/christianpflugradt/Passbird/releases/latest).

Each official GitHub release publishes a `passbird.jar` asset. The `latest` release link always points to the newest official stable release. Manual publish runs create opt-in development prereleases on the full releases page. Alternatively, you can build Passbird yourself by cloning the project repository and running the Gradle jar task.

### Running Passbird

Passbird runs on all major operating systems and requires Java 17 or higher.

To start Passbird, use the following command:

`java -jar passbird.jar home-directory`

Replace home-directory with the path to an existing private directory where your configuration file is stored. This directory is also used for import/export operations and, by default, for backup storage. Prefer a location owned by your user account rather than a shared system directory. Examples:
- **Linux**: ~/.passbird
- **Windows**: "%LOCALAPPDATA%\Passbird"

Avoid shared system locations such as `/etc` or `Program Files`.

Note: Use quotes if the path contains spaces.

You may optionally specify an initial Nest (explained in detail later) by adding its Nest Slot number (1–9). For example:

`java -jar passbird.jar home-directory 1`

This starts Passbird with the Nest at Slot 1 selected.
Any explicit initial Nest argument outside Slots 1 through 9 is rejected and Passbird shuts down instead of silently selecting the default Nest.

### Setup

On first launch, Passbird will guide you through its setup process. You will be prompted to:
1. Specify a home-directory.
2. Create a master password for securing the Java Keystore.

The master password must be entered each time you run Passbird. Entering the incorrect password three times will terminate the program.

Tip: If setup is triggered accidentally, press any key other than c to exit without making changes.

If Passbird cannot decrypt `passbird.tree` during startup, it reports the failure and terminates without loading an empty password tree.

### Tutorial: Your first Password

#### 1. Create a Password

After setup, start Passbird and type: `semail`

This creates a secure password for the identifier email. In Passbird, such identifiers are called EggIds, as passwords are metaphorically stored in Eggs.

#### 2. Copy the Password to Clipboard

Type: `gemail`

The password is now copied to your clipboard. By default, the clipboard is cleared after 10 seconds. You can adjust this timeout or disable clipboard clearing in the configuration file (discussed later).

#### 3. View the Password

To display the password in the terminal, type: `vemail`

#### 4. Discard the Password

Since this is just a tutorial, discard the password by typing: `demail`

This moves the Egg to Passbird's trash instead of deleting it permanently. Use `d!email` if you want to skip the trash and delete it irrevocably.

#### Summary of Commands Used

In this tutorial, you’ve used these basic commands, all of which operate on an EggId:
1. set: Creates or updates a password for the specified EggId.
2. get: Copies the password for the EggId to the clipboard.
3. view: Displays the password in the terminal.
4. discard: Moves the Egg and its password to trash.

Finally, type: `q`

to quit Passbird.

## Configuration

After completing setup, Passbird generates a configuration file named `passbird.yml`. This file contains customizable parameters, structured as shown below:

```yaml
application:
  backup:
    location: backups
    numberOfBackups: 10
    configuration:
      enabled: true
    keyStore:
      enabled: true
    passwordTree:
      enabled: true
  exchange:
    promptOnExportFile: true
  flow:
    loginProteinSlot: 0
    globalHotkey:
      enabled: false
      key: P
  inactivityLimit:
    enabled: false
    limitInMinutes: 10
  trash:
    retentionDays: 365
  password:
    length: 20
    specialCharacters: true
    promptOnRemoval: true
    customPasswordConfigurations:
  yolk:
    algorithm: SHA1
    copyToClipboard: true
    digits: 6
    periodSeconds: 30
adapter:
  clipboard:
    nativeTooling:
      enabled: true
    reset:
      enabled: true
      delaySeconds: 10
  keyStore:
    location:
  passwordTree:
    location:
    verifyChecksum: true
    verifySignature: true
  userInterface:
    ansiEscapeCodes:
      enabled: false
    audibleBell: false
    secureInput: true
domain:
  eggIdMemory:
    enabled: true
    persisted: false
    updateOnFavoriteUse: true
  protein:
    secureProteinStructureInput: true
    promptForProteinStructureInputToggle: false
    templates: []
```

You may modify the parameters to suit your needs by editing the YAML file in a text editor. Ensure the file adheres to valid YAML syntax and only includes supported parameters. If you omit parameters, Passbird will revert to defaults.

If the configuration file cannot be loaded, Passbird reports the configuration error and terminates instead of treating the file as missing and starting setup.

Patch and minor updates preserve the meaning of existing settings and defaults. Omitting a newly added optional setting preserves existing behavior.

For a complete list of configuration settings and their descriptions, consult the [CONFIGURATION.md](CONFIGURATION.md) file. It provides an exhaustive reference to all available parameters, their purposes, and how to customize them.

The `verifySignature` setting checks the password tree's built-in file signature marker. It is not a separate cryptographic digital signature.

By default, Passbird tries native clipboard utilities first and falls back to Java's clipboard integration only when needed. You can disable native clipboard tooling with `adapter.clipboard.nativeTooling.enabled: false`.

### Custom Password Configuration

Passbird supports up to nine custom password configurations for specific use cases (e.g., PINs or highly secure passwords). Each configuration has seven customizable properties:
1. name: A descriptive name for the configuration.
2. length: The length of the generated password.
3. hasNumbers: Include numeric characters.
4. hasLowercaseLetters: Include lowercase letters.
5. hasUppercaseLetters: Include uppercase letters.
6. hasSpecialCharacters: Include non-alphanumeric characters (e.g., !@#$%^&*).
7. unusedSpecialCharacters: Specify any special characters to exclude.

```yaml
customPasswordConfigurations:
    - name: example with default settings
      length: 20
      hasNumbers: true
      hasLowercaseLetters: true
      hasUppercaseLetters: true
      hasSpecialCharacters: true
      unusedSpecialCharacters: ""
    - name: alphanumeric
      length: 32
      hasSpecialCharacters: false
    - name: only common special characters
      length: 28
      unusedSpecialCharacters: " \":'`&!"
    - name: very secure
      length: 48
    - name: PIN-4
      length: 4
      hasLowercaseLetters: false
      hasUppercaseLetters: false
      hasSpecialCharacters: false
    - name: PIN-5
      length: 5
      hasLowercaseLetters: false
      hasUppercaseLetters: false
      hasSpecialCharacters: false
```

Defining Custom Configurations
- Modify the customPasswordConfigurations section in passbird.yml to define your custom settings.
- If a property is omitted, Passbird uses the default value for that property.

Tip: Custom configurations are especially useful for generating passwords tailored to systems with specific requirements, such as numeric-only PINs.

## Usage

Passbird uses a simple, command-based syntax to manage passwords. Each password is stored in an Egg, identified by a unique EggId.

For example, if you want to store your email account password and choose email as its EggId:
- To create and save a password for email, enter: `semail`

The s command stands for “set” and generates a random password for the specified EggId. If the EggId already exists, the password will be replaced.

- To copy the password to the clipboard, enter: `gemail`

The g command stands for “get” and copies the password to your clipboard.

You can access Passbird’s in-app help at any time by pressing h and then Enter.
Enter `h*` to view password-tree statistics before the same usage information.

    Usage: [command][parameter]
    A command takes at most one parameter which is usually an EggId.

    commands:
        g[EggId] (get)        Copies the password for the specified Egg to the clipboard.
        s[EggId] (set)        Sets a random password for the specified Egg, overwriting any existing one.
        s*[EggId] (set once)   Sets a random password for the specified EggId using a one-time configuration.
        c[EggId] (custom set) Prompts the user to input a custom password for the specified Egg.
        v[EggId] (view)       Displays the password for the specified Egg in the console.
        r[EggId] (rename)     Renames the specified Egg by prompting the user for a new EggId.
        d[EggId] (discard)    Moves the specified Egg to trash.
        d![EggId] (force)     Permanently deletes the specified Egg.
        d (trash)             Displays trashed Eggs and allows restoring them.

        e (export)            Exports the Password Tree to an AES-encrypted CSV ZIP file.
        e* (selective export) Exports selected Nests.
        i (import)            Imports passwords from an AES-encrypted CSV ZIP file into the Password Tree.
        i* (selective import) Imports one Nest from an AES-encrypted CSV ZIP file into a selected Nest Slot.
        k (keystore)          Changes the master password of the keystore.
        l (list)              Lists all EggIds in the current Nest.
        l[filter]             Lists EggIds in the current Nest whose name contains filter.
        l*                    Lists all EggIds across all Nests, grouped by Nest.
        l*[filter]            Lists EggIds across all Nests whose name contains filter, grouped by Nest.
        u[EggId]              Guides through using login, password, and optional Yolk for the specified Egg.
        . (repeat)            Repeats the last valid non-repeat command.
        h (help)              Displays this help menu.
        q (quit)              Exits the Passbird application.

        n (Nests)             Displays available Nests and related commands.
        f? (Favorites)        Displays Favorites-related usage information.
        m? (Memory)           Displays Memory-related usage information.
        p? (Proteins)         Displays Protein-related usage information.
        y? (Yolks)            Displays Yolk-related usage information.
        s? (Password configs) Displays available password configurations and related help.

### General Usage

Passbird saves vault changes as part of the command that makes them. If a write fails, Passbird reports the failure and restores the last saved state in the running session. The examples below use the email EggId:

`gemail` copies the password for the Egg identified by email to the clipboard.

`semail` sets a random password for the Egg identified by email. By default, the password is 20 characters long and includes digits, lowercase and uppercase letters, and special characters. If the EggId already exists, the existing password will be replaced.

`s*email` sets a random password for the Egg identified by email using a one-time configuration. Passbird prompts for the password length, whether numbers, lowercase letters, uppercase letters, and special characters should be included, and optionally for unused special characters.

`vemail` displays the password for the Egg identified by email in the terminal (standard output).

`demail` moves the Egg identified by email to trash.

`d!email` permanently deletes the Egg identified by email and skips the trash.

`d` shows the current trash. Enter a listed index to restore the matching Egg or press Enter to leave the trash view.

`cemail` prompts you to input a custom password for the Egg identified by email. The input is hidden by default when a console is available. Use this command if the system you’re storing the password for does not support Passbird’s standard password format. Be sure to verify your input immediately, as it is not confirmed.

`l` lists all EggIds in the current Nest.

`lmiro` lists EggIds in the current Nest whose name contains `miro`. Filtering is case-insensitive and preserves the original EggId casing in the output. When ANSI escape codes are enabled, only the matching substring is highlighted.

`l*` lists all EggIds across all Nests, grouped by Nest. When ANSI escape codes are enabled, each Nest/index header line is highlighted.

`l*miro` lists EggIds across all Nests whose name contains `miro`, grouped by Nest. When ANSI escape codes are enabled, each Nest/index header line is highlighted and only the matching substring inside each EggId is highlighted.

`.` repeats the last valid non-repeat command using the original command line,
even if the command was aborted or failed. Prompts ask for input again.

`k` changes the master password of the keystore. It prompts once for the current key, then prompts twice for the new
key. If the current key is incorrect, if either new-key input is empty, or if the repeated input does not match, the
operation is aborted.

`remail` prompts you to rename the Egg identified by email. The new EggId must be unique (not already in use).

`e` exports all non-trashed Eggs to an AES-encrypted `passbird-export.zip` file in the directory specified during program start. It asks whether to generate a random export password; enter `Y` to use a password generated with the default `s` criteria, or `n` to enter and repeat a password yourself.

`e*` previews deployed Nests and lets you export selected Nest Slots. Trashed Eggs are excluded.

`i` imports all Eggs from a `passbird-export.zip` file located in the directory specified during program start.

`i*` previews the Nests in `passbird-export.zip`, imports one selected Nest, and lets you restore it into a chosen Nest Slot.

Import requires AES-256 encryption on every entry of `passbird-export.zip`, including `manifest.txt`, `nests.csv`, `eggs.csv`, `proteins.csv`, and `yolks.csv`. The archive uses the password you enter or ask Passbird to generate. Keep this password safe. Passbird cannot recover it. After decryption, the export contains passwords and TOTP/MFA secrets. Handle the extracted CSV files as highly sensitive data.

### Nests

Nests are an advanced feature in Passbird, allowing you to organize passwords into categories. For example, you might create one Nest for online shopping, another for social networks, or separate Nests for personal and work-related accounts. To access Nest-specific help, press n followed by Enter.

    n (view)               Displays the current Nest, available Nests, and related commands.
    n0 (switch)            Switches to the default Nest.
    n[1-9] (switch)        Switches to the Nest in the specified Nest Slot (1–9).
    n[EggId] (assign) Assigns the specified EggId to a Nest selected interactively.
    n+[1-9] (create)       Creates a new Nest in the specified Nest Slot.
    n>[1-9] (move)         Moves the Nest in the specified Nest Slot to another free Nest Slot.
    n-[1-9] (discard)      Deletes the Nest in the specified Nest Slot.

### Proteins

Proteins allow you to store additional information alongside your passwords. While an Egg contains a password and its descriptive EggId, Proteins let you add up to ten extra data entries to the same Egg. Each Protein has a Type, which describes the kind of information (e.g., “user,” “URL,” or “recovery code”), and a Structure, which holds the actual data (e.g., “john.doe”).

To view commands related to Proteins, input `p?` and press Enter.

    p? (help)                Displays this help menu for Protein commands.
    p[EggId] (info)          Displays the Protein Types associated with the specified Egg.
    p*[EggId] (details)      Displays both the Protein Types and their Structures for the specified Egg.
    p[0-9][EggId] (copy)     Copies the Protein Structure in the specified Slot (0–9) to the clipboard.
    p+[EggId] (guided)       Guides through creating Proteins for the specified Egg.
    p+[0-9][EggId] (update)  Updates the Protein Structure and optionally the Type in the specified Slot.
    p-[0-9][EggId] (discard) Deletes the Protein Structure and Type from the specified Slot.

Consider an Egg identified by the EggId email. To view the Proteins associated with this Egg, input `pemail`. This command displays the Protein Types (e.g., “user,” “URL,” “recovery code”) without revealing the sensitive Structures. For instance, it might indicate that the Egg contains a user, a URL, and a recovery code.

To display the actual Protein Structures (sensitive data) alongside their Types, use `p*email`. This command functions similarly to `pemail`, but it additionally reveals the full content of the Structures.

If the Structure of a specific Protein is required in the clipboard, determine its Slot number (e.g., Slot 2 as shown in the `pemail` output) and use `p2email`. This will copy the content of Slot 2 directly to the clipboard.

Each Egg contains ten Protein Slots, which are initially empty. To create or update a Protein in a specific Slot, e.g. Slot 1, use `p+1email`. You will first be prompted to enter the Protein Type (e.g., “user”). If a Protein already exists in the specified Slot and no new Type is provided, the existing Type will remain unchanged. Next, you will be asked to input the Protein Structure. Pressing Enter without input will abort the creation or update process.

If you want to populate several Protein slots in one flow, use `p+email`. Passbird first lets you select a Protein template by index or choose `none`. Template mode prompts only for the configured slots and only asks for the Structure because the Type comes from the template. Choosing `none` walks through all ten slots and lets you enter, keep, or skip Type and Structure values slot by slot.

To delete a Protein from a specific Slot, e.g. Slot 1, input `p-1email`. This command removes both the Type and Structure from the specified Slot.

Protein templates are configured in `passbird.yml` under `domain.protein.templates`. Each template has a required `name` and may define any subset of slots `0` through `9` as Protein Types.

```yaml
domain:
  protein:
    templates:
      - name: web-login
        0: domain
        1: user
        2: description
```

### Yolks

Yolks let you store one TOTP secret per Egg. This is useful for services that require time-based one-time passwords in addition to the main password stored in the Egg.

To view commands related to Yolks, input `y?` and press Enter.

    y? (help)       Displays this help menu for Yolk commands.
    y[EggId] (view)       Displays the current TOTP code for the specified Egg.
    y+[EggId] (set)        Prompts for a TOTP secret or otpauth URI and stores it for the specified Egg.
    y-[EggId] (discard)    Deletes the Yolk stored for the specified Egg.

Use `y+[EggId]` to store either a Base32 secret or an `otpauth://totp` URI.

If you provide an `otpauth://totp` URI, Passbird reads the algorithm, digit count, and period from that URI. This is the usual way to configure non-standard TOTP settings.

If you provide only a Base32 secret, Passbird uses the fallback settings from `passbird.yml` under `application.yolk`. The default fallback settings match the most common TOTP setup used by sites such as GitHub:
- `algorithm: SHA1`
- `digits: 6`
- `periodSeconds: 30`

Use `y[EggId]` to open a blocking live view of the current TOTP code. Passbird shows `Press Enter to return.`, leaves a blank line, and then keeps the current code visible together with its remaining validity in seconds on the last line. That line is updated once per second until you press Enter.

By default, Passbird also copies the currently displayed Yolk code to the clipboard and automatically refreshes the clipboard again when the next code becomes valid. You can disable that with `application.yolk.copyToClipboard: false`.

Use `y-[EggId]` to discard the stored yolk again.

Yolks are persisted in the password tree, included in `passbird-export.zip` when present, and restored again through normal startup and migration handling.

### Favorites

Favorites let you pin up to ten frequently used EggIds per Nest for quick access. Favorites are stored in `passbird.tree`, so they survive restarts and move along with the rest of the password tree through backups and migrations.

To view commands related to Favorites, input `f?` and press Enter.

    f? (help)             Displays this help menu for Favorite commands.
    f (info)              Lists the favorite EggIds for the current Nest.
    f[0-9] (copy)         Copies the EggId from the specified Favorite Slot to the clipboard.
    f[0-9]Command (use)   Executes the specified command using the EggId from the given Favorite Slot.
    f+[0-9][EggId]        Assigns the specified EggId to the given Favorite Slot.
    f-[0-9]               Clears the specified Favorite Slot.

Use `f` to list the populated Favorite slots in the current Nest. If no Favorites are assigned for the current Nest, Passbird reports that the Favorite EggIds are empty.

To assign the EggId `email` to Favorite Slot 0, input `f+0email`. The Egg must exist in the current Nest.

Once stored, `f0` copies the favorited EggId to the clipboard. To reuse it for another command, input a command suffix such as `f0g` to run `gemail`, or `f0p+1` to run `p+1email`.

Favorites are maintained per Nest. Renaming an Egg updates matching Favorites, discarding or moving an Egg clears matching Favorites in the source Nest, restoring an Egg does not recreate Favorites automatically, and discarding a Nest clears that Nest's Favorites.

### Memory

The EggIdMemory stores up to ten of the most recently accessed EggIds for each Nest. This feature allows you to avoid retyping the same EggId repeatedly, which is particularly useful when performing multiple operations on the same Egg, such as setting multiple Proteins.

Unlike Favorites, Memory is filled automatically from recent use and can be disabled or left non-persistent through configuration.
You can also configure whether delegated Favorite commands such as `f0g` should populate EggIdMemory or leave memory reserved for non-favorite recent activity.

To view commands related to the EggIdMemory, input `m?`. This displays the following options:

    m? (help)           Displays this help menu for Memory commands.
    m (info)            Lists the EggIds currently stored in the EggIdMemory.
    m[0-9] (copy)       Copies the EggId from the specified Memory Slot to the clipboard.
    m[0-9]Command (use) Executes the specified command using the EggId from the given Memory Slot.

The `use memory` command is especially versatile. Consider an Egg identified by email. To copy its password to the clipboard, you would first input `gemail`. This action stores the EggId email in the most recent memory slot (Slot 0).

Restoring an Egg from trash also stores the restored EggId in memory slot 0 of the Nest it was restored into.

Subsequently, if you wish to set a Protein for this Egg, you could input `p+1email` directly. However, by using the memory feature, you may instead input `m0p+1`. This command invokes the `p+1` operation using the EggId stored in Slot 0, eliminating the need to retype "email".

The memory feature extends to other operations as well. For example:
- To rename the second most recently accessed EggId (stored in Slot 1), input `m1r`.
- To view the password for the third most recently accessed EggId (stored in Slot 2), input `m2v`.

At any time, you can input `m` to display the contents of the EggIdMemory. This command lists the EggIds currently stored in memory, ordered from most recently used (Slot 0) to least recently used (Slot 9).

### Use

The `use` command guides you through the values required for signing in
without requiring repeated command execution.

Start the flow with:

``` text
u[EggId]
```

The flow always follows the same order:

1.  Login (configured Protein slot, if not empty)
2.  Password
3.  Yolk (if available)

`Enter` always advances to the next step. If the global hotkey is
enabled, `Ctrl+Shift+<key>` performs the same action. Enter requires the terminal window to have focus, the hotkey instead can be used while another window, e.g. a web browser, has the focus.

Example:

``` text
Ctrl+Shift+P or Enter to continue

Login copied to clipboard.

Password copied to clipboard.

Yolk copied to clipboard.
482193 · 17s
```

During the Yolk step, Passbird reuses the normal live Yolk behavior. The
displayed token updates automatically whenever a new TOTP period begins
and, if clipboard updates are enabled, the new token is copied
automatically. If copying the Yolk to the clipboard fails, Passbird aborts the flow and reports the failure. Press `Ctrl+Shift+<key>` or `Enter` once more to return
to the normal Passbird prompt.

#### macOS

Passbird provides two hotkey backends on macOS: **Carbon** and
**Quartz**.

When `backend` is set to `auto`, Passbird currently selects **Carbon**.

##### Carbon

Carbon is the default because it works even while macOS Secure Input is
active and does not require Input Monitoring permission.

Carbon requires the JVM to be started on the first thread:

``` bash
java -XstartOnFirstThread -jar passbird.jar ...
```

Without `-XstartOnFirstThread`, the Carbon backend cannot be initialized
correctly.

Carbon is based on a legacy macOS API. Although it remains functional
today, Apple may remove it in a future macOS release. For that reason,
Quartz remains available as an alternative.

##### Quartz

Quartz uses the modern macOS event APIs.

Unlike Carbon, Quartz cannot receive the global hotkey while macOS
Secure Input is active. Secure Input is enabled by some applications
while sensitive text fields are focused.

Quartz also requires **Input Monitoring** permission for the terminal
application that launches Passbird. If the permission is missing,
Passbird opens the corresponding macOS Privacy & Security settings and
terminates. After granting permission, simply start Passbird again.

### Configuration

Global hotkeys are disabled by default to avoid introducing additional
platform-specific startup requirements for users who do not use the
guided flow.

``` yaml
application:
  flow:
    loginProteinSlot: 0
    globalHotkey:
      enabled: false
      key: P
      backend: auto
```


### Custom Passwords

Custom passwords are an advanced feature briefly introduced in the configuration section. Passbird allows you to define up to nine custom password configurations for specific use cases. These configurations can be applied using the set command by specifying the corresponding configuration index.

The command `semail` is interchangeable with `s0email`, which uses the default configuration. For custom configurations, use commands `s1email` through `s9email` to apply the respective custom settings, provided they have been defined in the configuration file.

The command `s*email` applies a one-time configuration entered interactively for the current command only. It does not modify `passbird.yml` or save a named password configuration.

To view all available configurations and their indices, input `s?`. Using the example configuration provided earlier, the output might appear as follows:

    0: Default
        20 characters
    1: example with default settings
        20 characters
    2: alphanumeric
        32 characters
        no special characters
    3: only common special characters
        28 characters
        unused special characters:  ":'`&!
    4: very secure
        48 characters
    5: PIN-4
        4 characters
        no letters
        no special characters
    6: PIN-5
        5 characters
        no letters
        no special characters
    
    Available Set Commands:

        s? (help)                  Displays an overview of available password configurations.
	    s[EggId] (set)             Sets a random password for the specified EggId using the default configuration.
        s*[EggId] (set once)       Sets a random password for the specified EggId using a one-time configuration.
        s[1-9][EggId] (set custom) Sets a random password for the specified EggId using a custom configuration.

## Development

### Verification

While working locally, prefer focused manual checks for the behavior you changed:

- `./gradlew test` runs the default unit-oriented suite and excludes tagged `integration`, `architecture`, and `property` tests.
- `./gradlew property` runs Kotest Property tests for persistence, exchange, backup, and crypto invariants.
- `./gradlew mutation` runs PIT mutation testing for high-risk persistence, exchange, backup, and security code.
- `./gradlew integration` runs tagged integration tests.
- `./gradlew architecture` runs the ArchUnit-based architecture suite.

The published Please Behave governor pinned in `mise.toml` manages local Git hooks:

- pre-commit runs Python and shell formatting checks and agent-spec consistency checks and stays under about two seconds
- pre-push runs Kotlin formatting, Detekt, production/test compilation, the complete `allTests` suite, dependency-license and coverage checks, JAR build and interactive smoke flow, workflow/release-helper tests and shared security/license checks

Run `mise trust`, `mise install`, `mise run setup` and `mise exec -- please sync --yes` to prepare the pinned validation tools, locked dependencies and managed hooks. Git and Bash remain host prerequisites. A desktop session is required locally; Linux CI prepares Xvfb, xauth and xclip.

Use `mise exec -- please run --at pre-commit` or `mise exec -- please run --at pre-push` for manual checks, and `mise exec -- git commit` / `mise exec -- git push` so hooks inherit the configured tools. Plain commands require mise shell activation or equivalent PATH setup; installing tools alone does not activate them. The published governor and credentials remain separate prerequisites.

Hooks are the final local gates. Do not repeat the complete gate manually before Git; inspect stored results with `please status --details`, fix failures and retry. `mise run verify` runs the deterministic pre-push checks and stops at the first failure. Native `preCommitCheck` and `prePushCheck` Gradle convenience tasks remain available.

CI retains Renovate PRs, main pushes and manual dispatch. Java 17/21/25 compatibility smoke tests run only in Release Candidate. Its single Check invocation runs the normal rules together with PIT; local hooks exclude PIT, an explicit `please run --at check` also runs it. Dependency vulnerabilities are audited independently of CI by the daily `dependency-audit.yml` workflow: OWASP Dependency-Check for the runtime classpath, with a monthly database rebuild and a summary of the normalized findings. It fails from the severity set in `AUDIT_FAIL_ON` (initially `medium`); the shared Security ruleset only verifies that the workflow exists. CodeQL retains its nightly Kotlin toolchain. Tests run offline with synthetic data; advisory/audit services are separate.

The independent Statistics workflow recalculates coverage, counts production lines of code (LOC) with scc and tests from the `allTests` results and sends the metrics to [badges-and-stuff](https://github.com/christianpflugradt/badges-and-stuff), which renders the badges; it needs the repository secret `STATISTICS_TOKEN`. Normal checks retain the 90% instruction and 85% branch coverage gates without publishing anything. See [repository governance](.please/README.md) for execution points, report artifacts and release contracts.

### Dependency Verification

Passbird uses Gradle dependency verification to record checksums for unsigned artifacts and trusted public keys for signed third-party dependencies and build plugins. The verification state lives in `gradle/verification-metadata.xml` and the ASCII-armored keyring `gradle/verification-keyring.keys`. This complements, but does not replace, the GitHub Actions Dependency Audit workflow.

When a dependency or Gradle plugin version changes, refresh the verification files with:

`./gradlew --refresh-keys --write-verification-metadata sha256,pgp --export-keys compileKotlin compileTestKotlin compileJava compileTestJava`

Review the diff before committing. If Gradle still reports key-download failures after refreshing keys, review any newly generated checksum fallback entries carefully before committing them.

### Commit Messages

Passbird imports its Conventional Commits check and advisory Gemini Flash-Lite header review from the shared rulesets. The review receives only the header; FAIL and ERROR stay visible without blocking commits. Export GEMINI_API_KEY in the shell invoking Git. Use `!` or a BREAKING CHANGE footer for breaking changes.

Supported commit types are:
- `fix`
- `feat`
- `build`
- `chore`
- `ci`
- `docs`
- `perf`
- `refactor`
- `revert`
- `style`
- `test`
- `config`

Scopes are optional. When a scope is used, it must be one of:

- `build`
- `clipboard`
- `config`
- `deps`
- `exchange`
- `favorites`
- `memory`
- `nests`
- `passwords`
- `proteins`
- `release`
- `security`
- `session`
- `storage`
- `ui`
- `yolks`

Use scopes for localized product features or technical areas. Use `session` for startup and inactivity, `storage` for password-tree persistence and backups, `security` for encryption and keystore handling, and `build` for build tooling. If a change is broad or cross-cutting, omit the scope. Documentation, tests and CI use their commit types with an optional feature scope; the `ci` type is usually scope-less.

Examples:

- `fix(storage): preserve checksum verification on restore`
- `feat(proteins): add update confirmation message`
- `refactor(memory): simplify memory command dispatch`
- `test(security): cover failed key loading`
- `docs(config): explain verifySignature behavior`
- `chore(deps): update dependency gradle to v9.5.1`
- `ci: refresh dependency-check cache`

## Frequently Asked Questions

### Is Passbird the right tool for me?
If you prefer the terminal to a graphical user interface and do not need to manage hundreds of passwords, Passbird might be a good choice for you. Note that Passbird does not use a hierarchical system for managing Eggs. As such, if you need to store hundreds of passwords, or if you require a detailed structure for related information like URLs or usernames, you may find it challenging to organize your data. 

### Is Passbird secure?
Passbird has not been reviewed by security experts. It operates entirely offline, encrypts its password tree with AES-GCM, and stores local key material in a Java KeyStore that is unlocked with your master password. Passbird also prefers byte-oriented handling for sensitive data where practical. These measures are intended to reduce exposure, but they are not a guarantee of security.

### Does Passbird support Unicode?
No. Many programs do not support Unicode characters in passwords, and some even restrict special characters like backslashes or spaces. Passbird translates every byte into an ASCII character. Inputting Unicode characters will result in multiple ASCII characters, which may cause inconsistencies and make certain Eggs undeletable. It is advised to avoid Unicode inputs. EggIds, Nest names and Protein Types must start with a letter and may contain only letters and digits; Passbird rejects anything else. Passwords and Protein Structures are not restricted.

### How do I update Passbird?
Passbird follows semantic versioning (`x.y.z`, where `x` is the major version, `y` the minor version, and `z` the patch level). To update to a minor or patch version, download the latest JAR file and use it as usual. For major updates, review the release notes carefully before upgrading for compatibility guidance.

You can find current and historical Passbird versions [on GitHub Releases](https://github.com/christianpflugradt/Passbird/releases). Official stable releases use plain semantic versions such as `7.0.8`. Manual publish runs create development prereleases with versions such as `7.0.8-dev.20261110.1`. Each release publishes the `passbird.jar` asset used by [Passbird-Updater](https://github.com/christianpflugradt/Passbird-Updater), which defaults to official stable releases and can opt into development prereleases with `--channel dev`, though manual updates are still the more conservative option.

Stable publication remains scheduled for Monday 03:23 Europe/Berlin; manual `release.yml` dispatch, `mise release` (waits for CI on main, then dispatches; `--follow` watches the run), `./gradlew publishPreview` and `mise run preview` create development prereleases. Plan determines a version without publishing, then Readiness and Candidate run in parallel. Readiness requires trusted successful CI for the exact main source. Candidate builds and smoke-tests the versioned JAR on Java 17, 21 and 25. Publish verifies and uploads those same bytes without rebuilding, with source/version/run/attempt metadata and checksums.

Stable releases use minor for feat, patch for fix/perf/chore/refactor/build/config/effective revert, and major for breaking changes. Test/ci/docs/style alone do not release. Scoped reverts cancel unreleased originals. Tags stay unprefixed for stable releases and use `dev-` for development prereleases. Monthly cleanup retains its 30-day prerelease policy. Partial CI reruns may retain successful jobs; Release reruns without the current attempt's complete candidate must rerun all jobs. Tag, release and asset publication are not atomic.

### What happens if I lose my master password or keystore file?
Losing your master password or keystore file results in permanent data loss. The master password is required to decrypt the database, and the keystore file stores the encryption key. Even recreating the keystore with the same master password will not regenerate the same encryption key.

If you forget your master password, your only recourse is brute force guessing.

### How do I back up my passwords?
Passbird supports file-based backups for the password database (`passbird.tree`), configuration file (`passbird.yml`), and keystore file (`passbird.sec`). These can be automatically managed through the backup settings in `passbird.yml`. Refer to the [configuration section](./CONFIGURATION.md) for details on enabling and customizing backups.

Password tree backups are only rotated when the decrypted tree content changes, so a fresh AES-GCM IV alone does not consume an additional backup slot.

While Passbird does not offer built-in online backup features, you can securely store these backup files using external tools like Nextcloud, Dropbox, or similar cloud services. Prefer per-user directories for local backup storage, and ensure that any backup location is well-protected, as these files contain sensitive data necessary for password recovery.

### Can Passbird integrate with browsers or other tools?
No. Passbird is designed with a 100% offline philosophy, ensuring maximum privacy and security. It does not integrate with browsers, plugins, or other tools. For users requiring browser integration, a different password manager may be more suitable.

### Can I run multiple instances of Passbird?
Yes, if each instance uses a separate home directory. For example, you might use one database for personal passwords and another for work passwords in different terminal windows. Running multiple instances against the same home directory is not recommended, as concurrent changes can overwrite each other.
