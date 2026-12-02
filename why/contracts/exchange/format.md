# passbird-export.zip v1

Passbird reads and writes the archive in the startup home directory. Each
ZIP entry, including the manifest, uses ZIP AES-256 with the nonempty archive
password. Import checks the encryption on the entries themselves and rejects
unencrypted or differently encrypted entries even when the manifest claims
AES-256. Passbird validates the complete archive before presenting a usable
preview or modifying the vault.

On a read or parse failure, Passbird overwrites the temporary plaintext CSV
buffers it still owns. Successfully parsed records remain available until
the caller finishes using them.

The UTF-8 manifest contains the following declarations, one per line.

```text
format=passbird-export
version=1
encryption=zip-aes-256
files=nests.csv,eggs.csv,proteins.csv,yolks.csv
```

The four required UTF-8 CSV files begin with the following exact headers.
CSV fields may be quoted, and a literal double quote inside a quoted field
is doubled.

| File | Header |
| --- | --- |
| `nests.csv` | `nest_slot,nest_name` |
| `eggs.csv` | `egg_id,nest_slot,password` |
| `proteins.csv` | `egg_id,nest_slot,slot,type,structure` |
| `yolks.csv` | `egg_id,nest_slot,secret,algorithm,digits,period` |

Each Nest slot is unique and ranges from 0 through 9. Slot 0 is the Default
Nest. Each EggId is unique within its Nest and refers to a declared Nest.
Protein and Yolk rows refer to an Egg by its Nest slot and EggId. A populated
Protein uses a unique slot from 0 through 9 and has both a Type and a
Structure. If an older v1 archive includes a Protein row with both fields
empty, import treats it as an empty slot. The exporter omits empty Protein
slots. Each Egg can carry one Yolk, with a canonical uppercase unpadded
Base32 secret and its algorithm, digit count and period in seconds.

The portable archive contains non-trashed credentials from the requested
Nests. On import, Passbird checks target Nest compatibility and applicable
overwrite confirmations. Once a valid import starts applying changes,
Passbird stops at a failed write and withholds the final success summary.
Earlier writes that succeeded can remain committed.
