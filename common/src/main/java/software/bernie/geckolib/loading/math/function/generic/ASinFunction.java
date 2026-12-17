package software.bernie.geckolib.loading.math.function.generic;

import software.bernie.geckolib.animation.state.ControllerState;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.function.MathFunction;

/**
 * {@link MathFunction} value supplier
 *
 * <p>
 * <b>Contract:</b>
 * <br>
 * Returns the arc-sine of the input value angle, with the input angle converted to radians
 */
public final class ASinFunction extends MathFunction {
    private final MathValue value;

    public ASinFunction(MathValue... values) {
        super(values);

        this.value = values[0];
    }

    @Override
    public String getName() {
        return "math.asin";
    }

    @Override
    public double compute(ControllerState controllerState) {
        final double value = this.value.get(controllerState);

        if (value >= 1)
            return 90;

        if (value == 0)
            return 0;

        if (value <= -1)
            return -90;

        return Math.toDegrees(Math.asin(value));
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public MathValue[] getArgs() {
        return new MathValue[] {this.value};
    }
}
