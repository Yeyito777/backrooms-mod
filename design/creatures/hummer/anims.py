"""The Hummer's keyframe animations, as the game's AnimationDefinition keyframes:
rotation degrees, position pixels with +y up, all ADDED to the model's default pose (abdomen x -8,
antennae x -25, y +-25), as the game does. Signs (checked in renders): left_wing z+ = down (right_wing mirrored),
right_wing y+ = swept back, body x- = nose up."""

C = "catmullrom"


def flap(period, up, down, cycles=1, down_frac=0.45):
    """left-wing z keyframes: up at the start of each beat, down after down_frac of it (a quicker downstroke)."""
    k = []
    for i in range(cycles):
        t0 = i * period
        k += [[round(t0, 4), [0, 0, -up], C], [round(t0 + period * down_frac, 4), [0, 0, down], C]]
    k.append([round(cycles * period, 4), [0, 0, -up], C])
    return k


def mirror(keys):
    return [[t, [v[0], -v[1], -v[2]]] + rest for t, v, *rest in keys]


def animations():
    A = {}

    # fly: fast flap, 0.2 s a beat, body quivers 1 px with each beat, nose slightly up
    wing = flap(0.2, 55, 30)
    A["fly"] = {"length": 0.2, "loop": True, "bones": {
        "body": {"rotation": [[0, [-8, 0, 0]]],
                 "position": [[0, [0, -0.5, 0], C], [0.09, [0, 0.5, 0], C], [0.2, [0, -0.5, 0], C]]},
        "left_wing": {"rotation": wing},
        "right_wing": {"rotation": mirror(wing)},
        "abdomen": {"rotation": [[0, [2, 0, 0], C], [0.09, [-3, 0, 0], C], [0.2, [2, 0, 0], C]]},
    }}

    # hover: two slower, wider beats per 1.2 s loop and one slow bob; held more upright, abdomen hanging
    wing = flap(0.6, 70, 38, cycles=2, down_frac=0.4)
    A["hover"] = {"length": 1.2, "loop": True, "bones": {
        "body": {"rotation": [[0, [-20, 0, 0], C], [0.6, [-14, 0, 0], C], [1.2, [-20, 0, 0], C]],
                 "position": [[0, [0, -1.5, 0], C], [0.6, [0, 1.5, 0], C], [1.2, [0, -1.5, 0], C]]},
        "left_wing": {"rotation": wing},
        "right_wing": {"rotation": mirror(wing)},
        "abdomen": {"rotation": [[0, [4, 0, 0], C], [0.24, [-6, 0, 0], C], [0.6, [4, 0, 0], C],
                                 [0.84, [-6, 0, 0], C], [1.2, [4, 0, 0], C]]},
        "left_antenna": {"rotation": [[0, [0, 0, 0], C], [0.6, [-7, 3, 0], C], [1.2, [0, 0, 0], C]]},
        "right_antenna": {"rotation": [[0, [0, 0, 0], C], [0.6, [-7, -3, 0], C], [1.2, [0, 0, 0], C]]},
    }}

    # rest: upside down on the ceiling (body rolled 180 about its length; the thorax's underside, 5 px above the
    # feet, becomes the top: place the entity 0.3125 below the ceiling). Wings swept back and pressed toward the
    # tile, antennae folded back over them. 8 s loop: one antenna twitch at 3 s, a wing shiver at 6.5 s.
    lw = [0, -30, 10]
    WP = [0, -1.5, 0]   # wings 1.5 px toward the belly (= toward the tile when upside down)
    A["rest"] = {"length": 8.0, "loop": True, "bones": {
        "body": {"rotation": [[0, [0, 0, 180]]]},
        "abdomen": {"rotation": [[0, [8, 0, 0]]]},
        "left_wing": {"position": [[0, WP]], "rotation": [[0, lw], [6.5, lw, C], [6.6, [0, -30, 2], C], [6.7, [0, -30, 14], C],
                                   [6.8, [0, -30, 6], C], [6.95, lw, C], [8.0, lw]]},
        "right_wing": {"position": [[0, WP]], "rotation": mirror([[0, lw], [6.5, lw, C], [6.6, [0, -30, 2], C], [6.7, [0, -30, 14], C],
                                           [6.8, [0, -30, 6], C], [6.95, lw, C], [8.0, lw]])},
        "left_antenna": {"rotation": [[0, [15, -110, 0]]]},
        "right_antenna": {"rotation": [[0, [15, 110, 0]], [3.0, [15, 110, 0], C], [3.12, [-5, 90, 0], C],
                                       [3.3, [19, 113, 0], C], [3.5, [15, 110, 0], C], [8.0, [15, 110, 0]]]},
    }}
    return A
