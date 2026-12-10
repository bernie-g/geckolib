package com.geckolib.util;

import com.google.gson.*;
import com.mojang.datafixers.util.Either;
import it.unimi.dsi.fastutil.ints.Int2ObjectFunction;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Array;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/// JSON helper class for various .json functions
public final class JsonUtil {
    /// Convert the given 'world units' value to its equivalent 'model units' value
    ///
    /// 1 block = 16 model units across
    public static double worldToModelUnits(double value) {
        return value * 16d;
    }

    /// Convert the given 'model units' value to its equivalent 'world units' value
    ///
    /// 1 block = 16 model units across
    public static double modelToWorldUnits(double value) {
        return value / 16d;
    }

    /// Parse an Either instance from a [JsonObject], throwing an exception if neither predicate matches
    public static <L, R> @Nullable Either<@Nullable L, @Nullable R> getEither(JsonObject obj,
                                                                              Predicate<JsonObject> leftPredicate, Predicate<JsonObject> rightPredicate,
                                                                              Function<JsonObject, @Nullable L> leftFactory, Function<JsonObject, @Nullable R> rightFactory) {
        return getEither(obj, null, leftPredicate, rightPredicate, leftFactory, rightFactory);
    }

    /// Parse an Either instance from a [JsonObject], with allowance for a short-circuiting null return
    public static <L, R> @Nullable Either<@Nullable L, @Nullable R> getEither(JsonObject obj, @Nullable Predicate<JsonObject> nullPredicate,
                                                                              Predicate<JsonObject> leftPredicate, Predicate<JsonObject> rightPredicate,
                                                                              Function<JsonObject, @Nullable L> leftFactory, Function<JsonObject, @Nullable R> rightFactory) {
        if (nullPredicate != null && nullPredicate.test(obj))
            return null;

        if (leftPredicate.test(obj))
            return Either.left(leftFactory.apply(obj));

        if (rightPredicate.test(obj))
            return Either.right(rightFactory.apply(obj));

        throw new JsonParseException("Invalid Json object, contained value was neither of the two possible formats!");
    }

    /// Parse a Vec3 instance from a raw .json input
    public static @Nullable Vec3 jsonToVec3(@Nullable JsonElement element) {
        if (element == null)
            return null;

        if (element.isJsonArray())
            return arrayToVec(jsonArrayToDoubleArray(element.getAsJsonArray()));

        if (element.isJsonObject()) {
            final JsonObject object = element.getAsJsonObject();

            if (!object.has("x") || !object.has("y") || !object.has("z"))
                throw new IllegalStateException("Json object input must have x, y, and z properties to parse into a Vec3: " + element);

            return new Vec3(GsonHelper.getAsDouble(object, "x"), GsonHelper.getAsDouble(object, "y"), GsonHelper.getAsDouble(object, "z"));
        }

        throw new IllegalStateException("Json input must be an array or object to parse into a Vec3: " + element);
    }

    /// Convert a [JsonArray] of doubles to a `double[]`
    ///
    /// No type checking is done, so if the array contains anything other than doubles, this will throw an exception
    ///
    /// A null input returns a 3-size array, as the typical expected use case is a 3-axis vector array
    public static double[] jsonArrayToDoubleArray(@Nullable JsonArray array) throws JsonParseException{
        if (array == null)
            return new double[3];

        double[] output = new double[array.size()];

        for (int i = 0; i < array.size(); i++) {
            output[i] = array.get(i).getAsDouble();
        }

        return output;
    }

    /// Converts a [JsonArray] of a given object type to an array of that object, deserialized from their respective [JsonElements][JsonElement]
    ///
    /// @param array The array containing the objects to be converted
    /// @param context The [com.google.gson.Gson] context for deserialization
    /// @param objectClass The object type that the array contains
    @SuppressWarnings("unchecked")
    public static <T> T @Nullable [] jsonArrayToObjectArray(@Nullable JsonArray array, JsonDeserializationContext context, Class<T> objectClass) {
        if (array == null)
            return null;

        T[] objArray = (T[])Array.newInstance(objectClass, array.size());

        for (int i = 0; i < array.size(); i++) {
            objArray[i] = context.deserialize(array.get(i), objectClass);
        }

        return objArray;
    }

    /// Converts a [JsonArray] to an array of objects, mapped using the mapping function
    ///
    /// @param array The array containing the objects to be converted
    /// @param mappingFunction The function to map a .json element to an object of the intended type
    public static <T> T @Nullable[] jsonArrayToObjectArray(@Nullable JsonArray array, Int2ObjectFunction<T[]> arrayFactory, Function<JsonElement, @Nullable T> mappingFunction) {
        if (array == null)
            return null;

        final T[] objArray = arrayFactory.apply(array.size());

        for (int i = 0; i < array.size(); i++) {
            final T object = mappingFunction.apply(array.get(i));

            if (object != null)
                objArray[i] = object;
        }

        return objArray;
    }

    /// Converts a [JsonArray] to a [List] of elements of a pre-determined type
    ///
    /// @param array The `JsonArray` to convert
    /// @param elementTransformer Transformation function that converts a [JsonElement] to the intended output object
    public static <T> List<T> jsonArrayToList(@Nullable JsonArray array, Function<JsonElement, T> elementTransformer) {
        if (array == null)
            return new ObjectArrayList<>();

        List<T> list = new ObjectArrayList<>(array.size());

        for (JsonElement element : array) {
            list.add(elementTransformer.apply(element));
        }

        return list;
    }

    /// Parse a [JsonObject] that contains keyed elements of either a singleton entry or an array of the same element type
    ///
    /// @param obj The base `JsonObject` to convert
    /// @param context The [Gson] deserialization context
    /// @param objectType The object class that the map should contain
    @Contract("null,_,_->null;!null,_,_->!null")
    public static <T> @Nullable Map<String, List<T>> jsonObjToVarArgsMap(@Nullable JsonObject obj, JsonDeserializationContext context, Class<T> objectType) {
        if (obj == null)
            return null;

        final Map<String, List<T>> map = new Object2ObjectOpenHashMap<>(obj.size());

        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            final JsonElement value = entry.getValue();
            final List<T> entries;

            if (value.isJsonArray()) {
                final JsonArray array = value.getAsJsonArray();
                entries = new ObjectArrayList<>(array.size());

                for (JsonElement element : array) {
                    entries.add(context.deserialize(element, objectType));
                }
            }
            else {
                entries = List.of(context.<T>deserialize(value, objectType));
            }

            map.put(entry.getKey(), entries);
        }

        return map;
    }

    /// Converts a [JsonObject] to a [Map] of String keys to their respective objects
    ///
    /// @param obj The base `JsonObject` to convert
    /// @param context The [Gson] deserialization context
    /// @param objectType The object class that the map should contain
    @Contract("null,_,_->null;!null,_,_->!null")
    public static <T> @Nullable Map<String, T> jsonObjToMap(@Nullable JsonObject obj, JsonDeserializationContext context, Class<T> objectType) {
        if (obj == null)
            return null;

        Map<String, T> map = new Object2ObjectArrayMap<>(obj.size());

        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            map.put(entry.getKey(), context.deserialize(entry.getValue(), objectType));
        }

        return map;
    }

    /// Converts a [JsonObject] to a [Map] of String keys to their respective [JsonPrimitive] objects
    ///
    /// @param obj The base `JsonObject` to convert
    /// @param context The [Gson] deserialization context
    /// @param mappingFunction The mapping function to convert a given element to its intended primitive type
    @Contract("null,_,_->null;!null,_,_->!null")
    public static <T> @Nullable Map<String, T> jsonObjToPrimitiveMap(@Nullable JsonObject obj, JsonDeserializationContext context, Function<JsonElement, T> mappingFunction) {
        if (obj == null)
            return null;

        Map<String, T> map = new Object2ObjectArrayMap<>(obj.size());

        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            map.put(entry.getKey(), mappingFunction.apply(entry.getValue()));
        }

        return map;
    }

    /// Retrieves an optionally present Long from the provided [JsonObject], or null if the element isn't present
    public static @Nullable Long getOptionalLong(JsonObject obj, String elementName) {
        return obj.has(elementName) ? GsonHelper.getAsLong(obj, elementName) : null;
    }

    /// Retrieves an optionally present Boolean from the provided [JsonObject], or null if the element isn't present
    public static @Nullable Boolean getOptionalBoolean(JsonObject obj, String elementName) {
        return obj.has(elementName) ? GsonHelper.getAsBoolean(obj, elementName) : null;
    }

    /// Retrieves an optionally present Float from the provided [JsonObject], or null if the element isn't present
    public static @Nullable Float getOptionalFloat(JsonObject obj, String elementName) {
        return obj.has(elementName) ? GsonHelper.getAsFloat(obj, elementName) : null;
    }

    /// Retrieves an optionally present Double from the provided [JsonObject], or null if the element isn't present
    public static @Nullable Double getOptionalDouble(JsonObject obj, String elementName) {
        return obj.has(elementName) ? GsonHelper.getAsDouble(obj, elementName) : null;
    }

    /// Retrieves an optionally present Integer from the provided [JsonObject], or null if the element isn't present
    public static @Nullable Integer getOptionalInteger(JsonObject obj, String elementName) {
        return obj.has(elementName) ? GsonHelper.getAsInt(obj, elementName) : null;
    }

    /// Convert a double array to a positional Vec3
    public static Vec3 arrayToVec(double[] array) {
        final double x;
        final double y;
        final double z;

        if (array.length == 1) {
            x = y = z = array[0];
        }
        else {
            x = array[0];
            y = array[1];
            z = array[2];
        }

        if (x == 0 && y == 0 && z == 0)
            return Vec3.ZERO;

        return new Vec3(x, y, z);
    }

    private JsonUtil() {}
}
