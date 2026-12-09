package com.geckolib.loading.math.function.limit;

import com.geckolib.animation.state.ControllerState;
import com.geckolib.loading.math.MathValue;
import com.geckolib.loading.math.function.MathFunction;
import org.jspecify.annotations.Nullable;

/// [MathFunction] value supplier
///
/// **Contract:**
///
/// Returns the first input value if is larger than the second input value and less than the third input value; or else returns the nearest of the second two input values
public final class ClampFunction extends MathFunction {
    private final MathValue value;
    private final MathValue min;
    private final MathValue max;

    public ClampFunction(MathValue... values) {
        super(values);

        this.value = values[0];
        this.min = values[1];
        this.max = values[2];
    }

    @Override
    public String getName() {
        return "math.clamp";
    }

    @Override
    public double compute(@Nullable ControllerState controllerState) {
        final double value = this.value.get(controllerState);
        final double min = this.min.get(controllerState);
        final double max = this.max.get(controllerState);

        if (min > max)
            return min;

        try {
            return Math.clamp(value, min, max);
        }
        catch (Exception ex) {
            return 0;
        }
    }

    @Override
    public int getMinArgs() {
        return 3;
    }

    @Override
    public MathValue[] getArgs() {
        return new MathValue[] {this.value, this.min, this.max};
    }
}
