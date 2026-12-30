# AI in Applied Synapse

I made the code and textures of this mod together with AI tools. This page says what they do and
what I do.

| AI tools | Fi3w0 |
|---|---|
| write a large part of the code | designs the mod: what goes in, how it plays, how the code is laid out |
| help draw the textures | works on the look, and has the last word on it |
| help with tests and docs | tests it by hand, and runs it on a live survival server |

The screenshots and animations on the pages are taken in the game.

## How the code is checked

- Unit tests for the logic that needs no Minecraft.
- Game tests on a real server with a real AE2 network.
- Client tests that open every screen and take pictures of it.
- Architecture rules that keep files small and parts separate.

[docs/testing.md](docs/testing.md) explains how to run them.

## Contributions

You can use AI tools for a pull request, or not. The same rules apply: understand your change,
test it, and fix what it breaks. See [CONTRIBUTING.md](CONTRIBUTING.md).
