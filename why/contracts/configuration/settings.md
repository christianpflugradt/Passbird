# passbird.yml

Passbird reads the YAML mapping in `passbird.yml` from its startup home. The
[configuration reference](../../../CONFIGURATION.md) specifies setting
names, meanings and defaults. The [usage guide](../../../README.md#configuration)
describes custom password profiles and Protein templates. The
[JSON Schema](passbird.schema.json) describes the documented YAML structure
after parsing it as a data object. Omitted settings take their documented
defaults. An explicit null is treated as omitted where the schema permits it.
For per-file backup overrides, omission or null inherits the common setting.

Unknown properties or invalid configuration cause startup to report an
error. Passbird also applies semantic validation, such as requiring unique
Protein template names within a list. Paths and OS-dependent capabilities
remain subject to the local environment.

Patch and minor releases preserve the meaning of valid documented settings
and defaults. Omitting a newly added optional setting preserves existing
behavior.
