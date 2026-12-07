import tubes, hand, sys
TUBES = ['glowstick', 'fluorescent_tube', 'fuse']
HAND = ['flashlight', 'battery', 'lighter', 'walkie_talkie', 'keycard', 'noclip_compass', 'stopped_clock']
for name in TUBES: getattr(tubes, name)().save(name)
for name in HAND: getattr(hand, name)().save(name)
try:
    import key; key.exit_key().save('exit_key')
except ImportError: pass
print('built')
