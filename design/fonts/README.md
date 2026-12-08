# Fonts

**Anek Latin** by Ek Type, licensed under the SIL Open Font License 1.1 (`AnekLatin-OFL.txt`).
Source: `github.com/google/fonts/ofl/aneklatin/AnekLatin[wdth,wght].ttf`.

The app bundles fixed instances cut from the variable font with fontTools:

| File (app/src/main/res/font) | wght | wdth |
|---|---|---|
| anek_regular.ttf | 400 | 100 |
| anek_medium.ttf | 500 | 100 |
| anek_semibold.ttf | 600 | 100 |
| anek_bold.ttf | 700 | 100 |
| anek_wide_semibold.ttf | 600 | 112 |
| anek_wide_bold.ttf | 700 | 112 |

```python
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
f = TTFont("AnekLatin[wdth,wght].ttf")
instancer.instantiateVariableFont(f, {"wght": 600, "wdth": 112}).save("anek_wide_semibold.ttf")
```
