package com.iamsandeshk.calculator.engine

import java.math.BigDecimal
import java.math.MathContext

/** base = (value + offset) × num ÷ den */
class MeasureUnit(
    val name: String,
    val symbol: String,
    num: String,
    den: String = "1",
    offset: String = "0",
    vararg names: String,
) {
    val num = if (num == "pi") BigMath.PI else BigDecimal(num)
    val den = if (den == "pi") BigMath.PI else BigDecimal(den)
    val offset = BigDecimal(offset)
    val aliases: Set<String> = (names.toList() + name.lowercase() + symbol.lowercase()).toSet()
}

class UnitGroup(val name: String, val units: List<MeasureUnit>)

object Units {
    private fun u(name: String, symbol: String, num: String, vararg names: String) =
        MeasureUnit(name, symbol, num, names = names)

    val groups = listOf(
        UnitGroup("Length", listOf(
            u("Metres", "m", "1", "metre", "meter", "meters"),
            u("Kilometres", "km", "1000", "kilometre", "kilometer", "kilometers", "kms"),
            u("Centimetres", "cm", "0.01", "centimetre", "centimeter", "centimeters", "cms"),
            u("Millimetres", "mm", "0.001", "millimetre", "millimeter", "millimeters"),
            u("Miles", "mi", "1609.344", "mile"),
            u("Yards", "yd", "0.9144", "yard"),
            u("Feet", "ft", "0.3048", "foot"),
            u("Inches", "in", "0.0254", "inch"),
            u("Nautical miles", "nmi", "1852", "nautical mile"),
        )),
        UnitGroup("Weight", listOf(
            u("Kilograms", "kg", "1", "kilogram", "kilo", "kilos", "kgs"),
            u("Grams", "g", "0.001", "gram", "gm", "gms"),
            u("Milligrams", "mg", "0.000001", "milligram"),
            u("Tonnes", "t", "1000", "tonne", "ton", "tons"),
            u("Quintals", "q", "100", "quintal"),
            u("Pounds", "lb", "0.45359237", "pound", "lbs"),
            u("Ounces", "oz", "0.028349523125", "ounce"),
            u("Tola", "tola", "0.0116638038", "tolas"),
        )),
        UnitGroup("Temperature", listOf(
            MeasureUnit("Celsius", "°C", "1", "1", "273.15", "c", "degree celsius", "degrees celsius"),
            MeasureUnit("Fahrenheit", "°F", "5", "9", "459.67", "f", "degree fahrenheit", "degrees fahrenheit"),
            u("Kelvin", "K", "1"),
        )),
        UnitGroup("Area", listOf(
            u("Square metres", "m²", "1", "square metre", "square meter", "square meters", "sq m", "sqm"),
            u("Square feet", "ft²", "0.09290304", "square foot", "sq ft", "sqft"),
            u("Square kilometres", "km²", "1000000", "square kilometre", "square kilometer", "square kilometers", "sq km"),
            u("Square yards", "yd²", "0.83612736", "square yard", "gaj", "sq yd"),
            u("Hectares", "ha", "10000", "hectare"),
            u("Acres", "ac", "4046.8564224", "acre"),
        )),
        UnitGroup("Volume", listOf(
            u("Litres", "L", "1", "litre", "liter", "liters", "ltr"),
            u("Millilitres", "mL", "0.001", "millilitre", "milliliter", "milliliters"),
            u("Cubic metres", "m³", "1000", "cubic metre", "cubic meter", "cubic meters"),
            u("US gallons", "gal", "3.785411784", "us gallon", "gallon", "gallons"),
            u("Imperial gallons", "imp gal", "4.54609", "imperial gallon"),
            u("US cups", "cup", "0.2365882365", "cups"),
            u("Tablespoons", "tbsp", "0.01478676478125", "tablespoon"),
            u("Teaspoons", "tsp", "0.00492892159375", "teaspoon"),
        )),
        UnitGroup("Speed", listOf(
            u("Metres per second", "m/s", "1", "mps"),
            MeasureUnit("Kilometres per hour", "km/h", "10", "36", "0", "kmph", "kph"),
            u("Miles per hour", "mph", "0.44704"),
            MeasureUnit("Knots", "kn", "1852", "3600", "0", "knot"),
        )),
        UnitGroup("Time", listOf(
            u("Seconds", "s", "1", "second", "sec", "secs"),
            u("Minutes", "min", "60", "minute", "mins"),
            u("Hours", "h", "3600", "hour", "hr", "hrs"),
            u("Days", "d", "86400", "day"),
            u("Weeks", "wk", "604800", "week"),
            u("Years of 365.25 days", "yr", "31557600", "year", "years"),
        )),
        UnitGroup("Data", listOf(
            u("Bytes", "B", "1", "byte"),
            u("Kilobytes", "KB", "1000", "kilobyte"),
            u("Megabytes", "MB", "1000000", "megabyte"),
            u("Gigabytes", "GB", "1000000000", "gigabyte"),
            u("Terabytes", "TB", "1000000000000", "terabyte"),
            u("Kibibytes", "KiB", "1024", "kibibyte"),
            u("Mebibytes", "MiB", "1048576", "mebibyte"),
            u("Gibibytes", "GiB", "1073741824", "gibibyte"),
        )),
        UnitGroup("Energy", listOf(
            u("Joules", "J", "1", "joule"),
            u("Kilojoules", "kJ", "1000", "kilojoule"),
            u("Kilocalories", "kcal", "4184", "kilocalorie", "calories"),
            u("Kilowatt hours", "kWh", "3600000", "kilowatt hour", "units of electricity"),
        )),
        UnitGroup("Pressure", listOf(
            u("Pascals", "Pa", "1", "pascal"),
            u("Kilopascals", "kPa", "1000", "kilopascal"),
            u("Bar", "bar", "100000"),
            u("Pounds per square inch", "psi", "6894.757293168"),
            u("Atmospheres", "atm", "101325", "atmosphere"),
        )),
        UnitGroup("Angle", listOf(
            u("Degrees", "°", "1", "degree", "deg"),
            MeasureUnit("Radians", "rad", "180", "pi", "0", "radian"),
            u("Gradians", "gon", "0.9", "gradian", "grad"),
        )),
    )

    fun convert(value: BigDecimal, from: MeasureUnit, to: MeasureUnit): BigDecimal {
        val base = value.add(from.offset).multiply(from.num).divide(from.den, MathContext.DECIMAL128)
        if (from.offset.signum() != 0 || to.offset.signum() != 0) {
            if (base.signum() < 0) fail("Temperatures can't go below absolute zero")
        }
        return BigMath.round(
            base.multiply(to.den).divide(to.num, MathContext.DECIMAL128).subtract(to.offset),
        ).let { if (it.abs() < BigDecimal("1E-28")) BigDecimal.ZERO else it }
    }

    fun group(name: String) = groups.first { it.name == name }

    /** Finds the pair of units two names can mean together, so "m" and "min" don't get confused. */
    fun pair(from: String, to: String): Pair<MeasureUnit, MeasureUnit>? {
        for (g in groups) {
            val a = g.units.firstOrNull { from.lowercase() in it.aliases } ?: continue
            val b = g.units.firstOrNull { to.lowercase() in it.aliases } ?: continue
            return a to b
        }
        return null
    }

    fun known(name: String) = groups.any { g -> g.units.any { name.lowercase() in it.aliases } }
}
