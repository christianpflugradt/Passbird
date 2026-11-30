# Starting Passbird

The supported invocation is `java -jar passbird.jar <home-directory> [<initial-nest>]`.
The first argument names an existing local directory. Quote it according to
the shell when it contains spaces. With no second argument, the session starts
in the Default Nest. The optional second argument is a slot number from 1
through 9 and selects a deployed Nest. An explicit slot outside that range is
an error and Passbird does not open a session.

The [startup and setup guide](../../../README.md#running-passbird) defines the
supported launch surface. Setup requires confirmation to initialize local
files. An existing vault requires successful master-password authentication
before the command prompt. Missing secure input or failure to restore an
existing tree ends startup without offering an empty vault.

Patch and minor releases preserve documented invocations and their effects.
