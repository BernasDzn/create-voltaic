# The GitHub wiki

The wiki is the in-game guide, written out. The guide's pages stay the only source: fix a page there,
then make the wiki again. What only the wiki has is in `pages/`: the front page, installing, questions,
settings, about.

```sh
git clone https://github.com/BernasDzn/create-voltaic.wiki.git /tmp/wiki/out
python3 tools/wiki/icons.py /tmp/wiki          # only after new pictures
python3 tools/wiki/make.py /tmp/wiki /tmp/wiki/out
python3 tools/wiki/check.py /tmp/wiki/out      # dead links, missing pictures
```

Then commit in `/tmp/wiki/out`, and push to the wiki itself. Without access to it, push the commit to this
repository's branch `wiki` and start the workflow *Wiki* under *Actions*, which hands it on. `make.py` writes every page and picture afresh, so an edit made
on GitHub itself is lost: bring it into the guide or into `pages/` first.

| File | What it is |
|---|---|
| `make.py` | guide pages to wiki pages, side bar, pictures |
| `reword.json` | sentences that only make sense on the guide's own screen: page, old text, new text. `make.py` stops when a page no longer has the old one. |
| `pages/` | the wiki's own pages. They take the guide's links (`guide:`, `item:`, `term:`, `key:`), `{picture:name:alt:width}` for one of the guide's pictures, `{photo:path:alt:width}` for a file of this repository and `{chapters}` |
| `check.py` | looks for dead links, missing pictures and leftovers |
| `shooter.patch`, `icons.py` | take the pictures |

## Taking the pictures

Every circuit, curve, recipe and machine of the guide is photographed by the game itself. `shooter.patch`
is never committed to the mod: apply it in a worktree of its own.

1. `git worktree add --detach ../shots && cd ../shots && git apply tools/wiki/shooter.patch`
2. Start a server and a client that joins it, in a window of 1200 x 1800.
3. `mkdir -p /tmp/wiki && printf '.*' > /tmp/wiki/go`, and press H in the game. Instead of the guide it draws one
   thing after another and saves each in `/tmp/wiki/shots`, about 25 minutes for all of them on a machine without
   a graphics card. `SHOOTER done` in the log says that it has finished.

`go` holds a pattern for the pages to take (`power/.*|parts/led`). Pictures that are there already are left alone,
so delete those that should be taken again. `/tmp/wiki/dump.json` comes with them: names, terminals and recipes.
A picture ending in `-b` is a circuit solved, or a machine opened. Those the log calls `unmet` ended on some other
state than the goal; delete them, and the page goes without an answer.

A picture is named after its page and the line its block starts on. Lines added above a block need its picture
taken again: `make.py` stops at one that isn't there.
