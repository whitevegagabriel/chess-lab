"""Build web instances from Google's Roboto Flex variable TTF.
Usage: python generate-roboto-flex.py path/to/source.ttf output-directory
Requires fonttools.
"""
import sys
from pathlib import Path
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools import subset

source, output = Path(sys.argv[1]), Path(sys.argv[2])
output.mkdir(parents=True, exist_ok=True)
with TTFont(source) as font:
    defaults = {axis.axisTag: axis.defaultValue for axis in font["fvar"].axes}
for weight, suffix, style in [(400, "regular", "Regular"), (500, "medium", "Medium"),
                              (600, "semibold", "SemiBold"), (700, "bold", "Bold")]:
    axes = dict(defaults, wght=weight, wdth=100, opsz=14)
    instance = instantiateVariableFont(TTFont(source), axes, inplace=True)
    options = subset.Options()
    options.name_IDs = ["*"]
    options.name_legacy = True
    options.name_languages = ["*"]
    subsetter = subset.Subsetter(options=options)
    ranges = [(0x0000,0x0250),(0x1e00,0x1f00),(0x2000,0x2070),(0x20a0,0x20d0),
              (0x2100,0x2300),(0x25a0,0x27c0)]
    subsetter.populate(unicodes=[c for a,b in ranges for c in range(a,b)] + [0xfeff,0xfffd])
    subsetter.subset(instance)
    values = {1:"Roboto Flex", 2:style, 3:f"RobotoFlex-{style}-web", 4:f"Roboto Flex {style}",
              6:f"RobotoFlex-{style}", 16:"Roboto Flex", 17:style}
    names = instance["name"]
    for record in list(names.names):
        if record.nameID in values:
            names.setName(values[record.nameID], record.nameID, record.platformID, record.platEncID, record.langID)
    instance.save(output / f"roboto_flex_{suffix}.ttf")
