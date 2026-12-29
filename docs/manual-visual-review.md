# Local manual visual review

Run the module's visual/client tests first, then inspect the generated images
locally with:

    bash scripts/manual-visual-review.sh

The GitHub workflow remains responsible for objective automated tests and
artifact generation. Subjective visual approval is local and must be completed
before publishing.

## Remnant 0.2.33

`TotemManualVisualGameTest` opens a production BookViewScreen once per locale
(zh_tw, en_us, ja_jp, es_es) and visits the virtual pages from TotemCore.
The physical written book stores a compact representation. Counting its pages
would miss the chapter. With just Core and Remnant the reader shows 49 pages,
including 40 Remnant content pages. Use the chapter title to locate them if
additional modules are present.

Check the first chapter page, smithing and dyeing, upgrade names and recipe
footers, then the four packing pages, recovery and world rules. Review both
sides of each spread. The world in this test deliberately turns owner-only
pickup off to verify the live rule indicator. Its default is on.
