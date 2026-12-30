package com.skyblockexp.ezcrates.core.animation;

import static com.skyblockexp.ezcrates.core.animation.Point.Tone.ACCENT;
import static com.skyblockexp.ezcrates.core.animation.Point.Tone.PRIMARY;
import static com.skyblockexp.ezcrates.core.animation.Point.Tone.SPARK;
import static java.lang.Math.PI;
import static java.lang.Math.cos;
import static java.lang.Math.sin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The shapes drawn around a crate after an opening. Each frame depends only on the tick, so a preset
 * can be tested without a server. To add one, add a constant here and its palette in ChestEffects.
 */
public enum ParticlePreset {
    /** Two strands climbing around the chest, ending in a flash at the top. */
    HELIX(60) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            for (int trail = 0; trail < 3; trail++) {
                double angle = (tick - trail * 0.6) * 0.32;
                double y = 0.1 + 2.2 * Math.max(0, tick - trail * 0.6) / duration();
                out.add(at(angle, 0.9, y, PRIMARY));
                out.add(at(angle + PI, 0.9, y, ACCENT));
            }
            if (tick >= duration() - 4) {
                ring(out, 0.3 + (tick - duration() + 4) * 0.2, 2.3, 16, 0, SPARK);
            }
        }
    },
    /** A wide funnel that tightens and lifts into a point. */
    VORTEX(50) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            double radius = 1.8 * (1 - t) + 0.1;
            for (int arm = 0; arm < 4; arm++) {
                double angle = arm * PI / 2 + tick * 0.35;
                out.add(at(angle, radius, 0.2 + 1.8 * t, PRIMARY));
                out.add(at(angle - 0.35, radius + 0.15, 0.1 + 1.8 * t, ACCENT));
            }
            if (t > 0.9) {
                sphere(out, (t - 0.9) * 8, 2.0, 12, SPARK);
            }
        }
    },
    /** Jets that arc up out of the lid and fall back around it. */
    FOUNTAIN(60) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            for (int jet = 0; jet < 8; jet++) {
                double life = ((tick + jet * 3) % 20) / 20.0;
                double y = 1.0 + 4 * 1.3 * life * (1 - life) - 0.9 * life;
                out.add(at(jet * PI / 4, 0.1 + 1.4 * life, y, jet % 2 == 0 ? PRIMARY : ACCENT));
            }
            if (tick % 6 == 0) {
                out.add(new Point(0, 1.2, 0, SPARK));
            }
        }
    },
    /** A short charge, then a sphere bursting outwards. */
    NOVA(36) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            if (tick < 16) {
                sphere(out, 1.4 * (1 - tick / 16.0) + 0.1, 1.4, 14, ACCENT);
                return;
            }
            double grown = (tick - 16) / 20.0;
            sphere(out, 0.2 + 1.6 * grown, 1.4, 48, tick % 2 == 0 ? PRIMARY : SPARK);
        }
    },
    /** Rings rolling out along the ground, one after another. */
    SHOCKWAVE(48) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            for (int wave = 0; wave < 3; wave++) {
                int age = tick - wave * 10;
                if (age >= 0 && age <= 20) {
                    ring(out, 0.6 + age * 0.11, 0.1, 28, 0, wave == 1 ? ACCENT : PRIMARY);
                }
            }
            if (tick % 10 == 0 && tick < 30) {
                ring(out, 0.3, 1.2, 8, 0, SPARK);
            }
        }
    },
    /** Three tilted orbits with a bright body on each, like an atom. */
    ATOM(70) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            for (int orbit = 0; orbit < 3; orbit++) {
                double yaw = orbit * PI / 3;
                for (int trail = 0; trail < 5; trail++) {
                    double angle = (tick - trail * 0.7) * 0.3 + orbit * 2;
                    double flat = 1.2 * cos(angle);
                    out.add(new Point(flat * cos(yaw), 1.0 + 0.8 * sin(angle), flat * sin(yaw),
                            trail == 0 ? SPARK : orbit == 1 ? ACCENT : PRIMARY));
                }
            }
        }
    },
    /** A pillar of light with a turning halo at its foot. */
    BEACON(60) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            double height = 4.0 * Math.min(1, t * 2.5);
            for (double y = 1.0 + (tick % 3) * 0.1; y <= 1.0 + height; y += 0.35) {
                out.add(new Point(0, y, 0, PRIMARY));
            }
            ring(out, 1.1, 0.15, 12, tick * 0.12, ACCENT);
            if (tick % 8 == 0) {
                ring(out, 0.5, 1.0 + height, 10, 0, SPARK);
            }
        }
    },
    /** Streaks falling from above that splash where they land. */
    METEOR(60) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            for (int meteor = 0; meteor < 6; meteor++) {
                int age = tick - meteor * 8;
                double angle = meteor * 2.4;
                if (age >= 0 && age < 12) {
                    double left = 1 - age / 12.0;
                    for (int tail = 0; tail < 3; tail++) {
                        out.add(at(angle, 1.2 + left + tail * 0.15, 0.2 + 3.5 * left + tail * 0.3,
                                tail == 0 ? PRIMARY : ACCENT));
                    }
                } else if (age >= 12 && age < 16) {
                    double spread = (age - 11) * 0.15;
                    for (int spark = 0; spark < 6; spark++) {
                        double around = spark * PI / 3;
                        out.add(new Point(1.2 * cos(angle) + spread * cos(around), 0.2,
                                1.2 * sin(angle) + spread * sin(around), SPARK));
                    }
                }
            }
        }
    },
    /** A turning wireframe box that closes in around the chest. */
    CUBE(56) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            double half = 1.2 - 0.6 * t;
            double turn = tick * 0.08;
            double reach = half * Math.sqrt(2);
            for (int corner = 0; corner < 4; corner++) {
                double a = turn + PI / 4 + corner * PI / 2;
                double b = a + PI / 2;
                for (int i = 0; i < 6; i++) {
                    double f = i / 6.0;
                    double x = reach * (cos(a) * (1 - f) + cos(b) * f);
                    double z = reach * (sin(a) * (1 - f) + sin(b) * f);
                    out.add(new Point(x, 0.8 - half, z, PRIMARY));
                    out.add(new Point(x, 0.8 + half, z, PRIMARY));
                    out.add(new Point(reach * cos(a), 0.8 - half + 2 * half * f, reach * sin(a), ACCENT));
                }
            }
        }
    },
    /** A five-pointed star traced on the ground, with flames rising from its tips. */
    STAR(60) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            double turn = tick * 0.04;
            double drawn = Math.min(1, t * 2);
            for (int edge = 0; edge < 5; edge++) {
                double a = turn + edge * 4 * PI / 5;
                double b = a + 4 * PI / 5;
                for (int i = 0; i < 10 * drawn; i++) {
                    double f = i / 10.0;
                    out.add(new Point(1.7 * (cos(a) * (1 - f) + cos(b) * f), 0.1,
                            1.7 * (sin(a) * (1 - f) + sin(b) * f), PRIMARY));
                }
                if (t > 0.5) {
                    out.add(at(a, 1.7, 0.1 + (t - 0.5) * 3, tick % 2 == 0 ? ACCENT : SPARK));
                }
            }
        }
    },
    /** A crown that settles down onto the chest and glitters. */
    CROWN(60) {
        @Override
        void draw(List<Point> out, int tick, double t) {
            double base = 2.4 - 1.1 * Math.min(1, t * 1.8);
            double turn = tick * 0.06;
            ring(out, 0.7, base, 20, turn, PRIMARY);
            for (int i = 0; i < 20; i++) {
                double peak = 0.45 * Math.abs(i % 4 - 2) / 2.0;
                out.add(at(turn + i * PI / 10, 0.7, base + 0.1 + peak, PRIMARY));
                if (i % 4 == 0) {
                    out.add(at(turn + i * PI / 10, 0.7, base + 0.7, ACCENT));
                }
            }
            if (t > 0.55 && tick % 3 == 0) {
                sphere(out, 1.0, base + 0.2, 8, SPARK);
            }
        }
    };

    private final int duration;

    ParticlePreset(int duration) {
        this.duration = duration;
    }

    /** Length in ticks. */
    public int duration() {
        return duration;
    }

    public List<Point> frame(int tick) {
        List<Point> out = new ArrayList<>();
        if (tick >= 0 && tick < duration) {
            draw(out, tick, (double) tick / duration);
        }
        return out;
    }

    abstract void draw(List<Point> out, int tick, double progress);

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<ParticlePreset> byId(String id) {
        for (ParticlePreset preset : values()) {
            if (preset.id().equalsIgnoreCase(id)) {
                return Optional.of(preset);
            }
        }
        return Optional.empty();
    }

    private static Point at(double angle, double radius, double y, Point.Tone tone) {
        return new Point(radius * cos(angle), y, radius * sin(angle), tone);
    }

    private static void ring(List<Point> out, double radius, double y, int count, double turn, Point.Tone tone) {
        for (int i = 0; i < count; i++) {
            out.add(at(turn + 2 * PI * i / count, radius, y, tone));
        }
    }

    /** Points spread evenly over a sphere (golden angle). */
    private static void sphere(List<Point> out, double radius, double y, int count, Point.Tone tone) {
        for (int i = 0; i < count; i++) {
            double height = 1 - 2 * (i + 0.5) / count;
            double around = radius * Math.sqrt(1 - height * height);
            out.add(at(i * PI * (3 - Math.sqrt(5)), around, y + radius * height, tone));
        }
    }
}
