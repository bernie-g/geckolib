## GeckoLib v5.6-alpha-1

### Changes
- Update to 26.4
- Added `1.21.20` to the known geometry format versions
- Fixed the `relative_to` section in animations json throwing an error on parsing
- Fixed `AnimationController`'s easing override not being changeable mid-animation
- Fixed reverse-animations skipping keyframes
- Some animation performance improvements
- Animations no longer transition in when it's the first animation the controller ever plays
- Ensure loaded JSON files preserve their entry order for reliable molang operation
- Fixed animations with keyframes not at the start of the timeline sometimes animating incorrectly
- Fixed looping/held controllers still progressing even when the `PlayState` is `STOP`
- Fixed one more animation pass occurring when a controller is just stopped, even when there's no transition ticks
- Fixed stopped animations not restarting when starting up again
- Fixed some logical issues with additive animations and resets
- Incorrectly used actor queries will no longer crash at runtime
- Fixed a bug where triggered animations permanently lock up animation controllers
- Fixed `math.clamp` crashing if used incorrectly
- Fixed certain animations snapping back at the end if they had transition ticks that didn't quite match a tick length
- Added support for multi-value keyframe markers in animation `json`s
- Fixed `ItemArmorGeoLayer` seemingly breaking animations of animatables it was placed on, if wearing a helmet
- Fixed the first animation frames an animatable plays skipping instead of transitioning if the controller has transition ticks
- Fixed animations not interpolating cleanly if starting part-way into an animation
- Fixed some issues with the CatmullRom spline implementation