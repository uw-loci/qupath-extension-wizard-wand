# Wizard Wand developer glossary

One name per concept in new code, comments and docs. The project-wide rules are in
`agents/extension-team/shared/NAMING_AND_CONCEPTS.md` (QPSC monorepo); this file adds the terms
specific to this extension and lists the names that must not change. Everything below was read
from the code; when the code changes, change this file in the same commit.

## Terms

| Concept | Use | Where |
|---|---|---|
| Wand type | the color space the wand compares pixels in: `GRAY`, `RGB`, `LAB_DISTANCE`, `HSV` | `WizardWandType` |
| Sensitivity | how far from the clicked color a pixel may be and still be selected; higher selects more, in every wand type | `WizardWandParameters` |
| Sensitivity preset | a built-in pair of sensitivity and closing size: `FINE`, `STANDARD`, `BROAD`, `AGGRESSIVE` | `SensitivityPreset` |
| User preset | a named copy of every persistent wand setting, saved by the user | `WizardWandUserPresets.UserPreset` |
| Dwell | holding the mouse still: after the dwell delay a sensitivity boost grows until it reaches the maximum boost, and the selection expands from the click point | `DwellExpansionTimer` |
| Edge aware | intensity edges in the image act as barriers the selection does not cross; the strength sets how many edges count, the normalization mode how they are picked | `WizardWandPreferences`, `EdgeNormalizationMode` |
| Fixed downsample | a wand that works at one chosen downsample level, independent of the viewer's zoom | `WizardWandParameters` |
| Tuning | deriving wand settings from a selection (window `Wizard Wand - Tune from selection`) | `WizardWandTuner`, `WizardWandTuningDialog` |

## Look-alikes that stay separate

| Pair | Difference |
|---|---|
| sensitivity preset / user preset | built-in and fixed (an enum) / saved by the user as JSON in one preference |
| `WizardWandParameters` / `WizardWandPreferences` | the first holds the preference keys and their values; the second is the pane shown in QuPath's Preferences |

## Never change

Contracts with saved preferences. These keys have no `wizardwand.` prefix and live in QuPath's
shared preference node, so they stay exactly as written. Add to them; do not rename or remove.

- **Preference keys** in `WizardWandParameters`: `wizardWandType`, `wizardWandSensitivityV4`,
  `wizardWandSigma`, `wizardWandUseOverlays`, `wizardWandStrictConnectivityV2`,
  `wizardWandPixelExactContours`, `wizardWandMorphKernelSize`, `wizardWandFillHoles`,
  `wizardWandMinHoleSizeV2`, `wizardWandEdgeAware`, `wizardWandEdgeStrength`,
  `wizardWandEdgePyramidOffsetV2`, `wizardWandEdgeNormalizationMode`,
  `wizardWandSimplifyToleranceV2`, `wizardWandAggressiveSimplifyTolerance`,
  `wizardWandDwellDelay`, `wizardWandDwellExpansionRate`, `wizardWandDwellMaxBoostV2`,
  `wizardWandFixedDownsample`, `wizardWandFixedDownsampleLevel`,
  `wizardWandUseEnhancedBrushHandler`; and `wizardWandUserPresets` in `WizardWandUserPresets`.
  A `V2` / `V4` suffix means the key was replaced to give every user a new default; a new
  default is made the same way, with a new key, never by reusing an old one.
- **Enum constant names stored as preference values and in user presets**: `WizardWandType`
  (`GRAY`, `RGB`, `LAB_DISTANCE`, `HSV`) and `EdgeNormalizationMode` (`RELATIVE`, `ABSOLUTE`).
- **User preset JSON** (a list in the preference `wizardWandUserPresets`): every component name
  of the record `UserPreset` as Gson writes it (`name`, `wandType`, `sensitivity`, `sigma`,
  `useOverlays`, `strictConnectivity`, `morphKernelSize`, `fillHoles`, `minHoleSize`,
  `edgeAware`, `edgeStrength`, `edgePyramidOffset`, `edgeNormalizationMode`,
  `simplifyTolerance`, `aggressiveSimplifyTolerance`, `dwellDelay`, `dwellExpansionRate`,
  `dwellMaxBoost`, `fixedDownsample`, `fixedDownsampleLevel`, `useEnhancedBrushHandler`).
- **Window titles** `Wizard Wand - Save Preset`, `Wizard Wand - Reset Preferences`,
  `Wizard Wand - Tune from selection`: saved window positions are keyed on the title.

There is no scripting API class and no measurement or metadata is written; the tool edits
annotations through QuPath's own objects.
