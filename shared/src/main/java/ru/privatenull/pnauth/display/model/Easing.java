package ru.privatenull.pnauth.display.model;

public enum Easing {
    LINEAR {
        @Override
        public float apply(float progress) {
            return progress;
        }
    },
    EASE_IN {
        @Override
        public float apply(float progress) {
            return progress * progress;
        }
    },
    EASE_OUT {
        @Override
        public float apply(float progress) {
            return 1F - (1F - progress) * (1F - progress);
        }
    },
    EASE_IN_OUT {
        @Override
        public float apply(float progress) {
            if (progress < .5F) {
                return 2F * progress * progress;
            }
            return 1F - (float) Math.pow(-2F * progress + 2F, 2.0) / 2F;
        }
    };

    public abstract float apply(float progress);
}
