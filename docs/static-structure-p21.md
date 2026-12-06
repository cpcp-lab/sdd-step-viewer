# Static Structure: `step.p21`

This document describes the classes of package `step.p21`, the syntax layer that reads ISO 10303-21 (Part 21) files. It is part of the static structure described in `static-structure.md`. The package covers requirements FR-1.1, FR-1.2, and FR-1.4.

`step.p21` turns a STEP file into an untyped image of the file: a `Part21File` that holds the header and one record per `#n = …` instance. It does not know which entity types exist, and it does not resolve references between instances. Those tasks belong to `step.build` (see `static-structure.md` §5 and `dynamic-process.md`).

The implementation is in `src/main/java/step/p21/`.

## 1. Class diagram

`Token` and `TokenType` are left out of the diagram, and only the main methods are shown. Of the `Parameter` subclasses, only three representative ones are drawn; the others are listed in section 3. `*--` is composition: a `Part21File` owns its records, and a record owns its parameters.

```plantuml
@startuml
set separator none
hide empty members
skinparam classAttributeIconSize 0
skinparam packageStyle rectangle

package "step.p21" {
  class Part21Reader {
    + read(file : File) : Part21File
    + read(reader : Reader) : Part21File
  }
  class Lexer {
    + nextToken() : Token
    + peek() : Token
  }
  class Part21File {
    + get(id : int) : InstanceRecord
    + size() : int
    + records() : Collection<InstanceRecord>
    + findByType(name : String) : List<InstanceRecord>
  }
  class Header {
    + getPreprocessorVersion() : String
    + getOriginatingSystem() : String
    + getSchemaNames() : List<String>
  }
  abstract class InstanceRecord {
    - id : int
    - line : int
    + {abstract} typeNames() : List<String>
    + {abstract} key() : String
    + {abstract} isComplex() : boolean
    + asSimple() : SimpleRecord
    + asComplex() : ComplexRecord
  }
  class SimpleRecord {
    - typeName : String
    + param(i : int) : Parameter
    + paramCount() : int
  }
  class ComplexRecord {
    + part(typeName : String) : SimpleRecord
    + parts() : List<SimpleRecord>
  }
  abstract class Parameter {
    + {abstract} kind() : String
    + asDouble() : double
    + asInt() : int
    + asString() : String
    + asBoolean() : boolean
    + asEnum() : String
    + asReference() : int
    + asList() : List<Parameter>
    + isUnset() : boolean
    + isDerived() : boolean
  }
  class NumberParam {
    + isInteger() : boolean
  }
  class ReferenceParam
  class ListParam {
    + size() : int
  }
  class Part21Exception {
    + getLine() : int
  }
}

Part21Reader ..> Lexer : uses
Part21Reader ..> Part21File : creates
Part21Reader ..> Part21Exception : throws
Part21File *-- "1" Header
Part21File *-- "*" InstanceRecord : records\n(by id, in file order)

InstanceRecord <|-- SimpleRecord
InstanceRecord <|-- ComplexRecord
ComplexRecord *-- "1..*" SimpleRecord : parts
SimpleRecord *-- "*" Parameter : params

Parameter <|-- NumberParam
Parameter <|-- ReferenceParam
Parameter <|-- ListParam
ListParam *-- "*" Parameter : elements

note left of Parameter
  Other subclasses (omitted, see section 3):
  StringParam, EnumParam, TypedParam,
  UnsetParam, DerivedParam
end note

note bottom of ReferenceParam
  holds only the id (#n);
  not resolved in step.p21
end note
@enduml
```

## 2. Classes

| Class | Overview |
| --- | --- |
| `Part21Reader` | Reads a file (`read(File)`, decoded as ISO-8859-1) or a `Reader` (`read(Reader)`), and returns a `Part21File`. It uses `Lexer`, and parses the HEADER and DATA sections by recursive descent. It does not depend on whitespace or line breaks (FR-1.4). Syntax errors are reported as `Part21Exception` with the line number. |
| `Lexer` | Splits the text into `Token`s with `nextToken()` and `peek()`. The tokens are keywords (including `ISO-10303-21`), `#n` instance names, integers, reals, strings (`''` is decoded to `'`, and line breaks inside a string are dropped), enumerations (`.T.`), `$`, `*`, and punctuation. It skips whitespace and comments (`/* … */`). |
| `TokenType` / `Token` | A token: its `TokenType` (enum), its text, and the line where it starts. |
| `Part21File` | The result of parsing: a `Header` plus the `InstanceRecord`s in file order. `get(id)` returns the record, or null if there is none. Also `size()`, `ids()`, `records()`, and `findByType(name)`, which returns the simple and complex instances that have the type. |
| `Header` | The header entities. `entry(name)` gives the raw parameters. The accessors are `getDescription()`, `getFileName()`, `getTimeStamp()`, `getPreprocessorVersion()` (the exporter, e.g. "Open CASCADE STEP processor 7.6" or "sldprt2step"), `getOriginatingSystem()`, and `getSchemaNames()` (the AP214 schema). |
| `InstanceRecord` (abstract) | One `#n = …` instance. It holds `getId()` and `getLine()`, and declares the polymorphic methods `typeNames()`, `key()`, `isComplex()`, and `hasType(name)`. `asSimple()` and `asComplex()` return the record as the subclass, or throw. |
| `SimpleRecord` | A simple instance `TYPE(params…)`: `getTypeName()`, plus the parameters through `param(i)`, `paramCount()`, and `params()`. `key()` is the type name. |
| `ComplexRecord` | A complex instance `(TYPE_A(…) TYPE_B(…) …)`: an ordered list of partial `SimpleRecord`s, one for each type, with the id of the complex instance (FR-1.2). `part(typeName)` looks up a partial record. `key()` joins the sorted type names with `+`, e.g. `LENGTH_UNIT+NAMED_UNIT+SI_UNIT`. |
| `Part21Exception` | An unchecked exception for syntax errors and for reading a parameter as the wrong kind. `getLine()` gives the line, or -1. |

## 3. Parameter values

Parameter values form a small class hierarchy. Each class answers only the accessors that make sense for it. For example, `asDouble()` on a `StringParam` throws `Part21Exception`. A builder can therefore read values without `instanceof` checks (NFR-3.2).

```
Parameter (abstract)    kind(), asDouble(), asInt(), asString(), asBoolean(), asEnum(),
                        asReference(), asList(), isUnset(), isDerived()
├── NumberParam         12, 7., 1.E-07
├── StringParam         'text'
├── EnumParam           .T., .F., .UNSPECIFIED., .PCURVE_S1.   (asBoolean() for .T./.F.)
├── ReferenceParam      #123
├── ListParam           ( … )
├── UnsetParam          $   (optional value omitted)
├── DerivedParam        *   (value derived from other attributes, e.g. ORIENTED_EDGE start/end)
└── TypedParam          LENGTH_MEASURE(1.E-07)   (a value wrapped in a defined type)
```

Notes:

- `NumberParam` remembers whether the value was written as an integer. `asDouble()` accepts both integers and reals, and `asInt()` accepts integers only.
- `TypedParam` passes the value accessors on to the wrapped value, so `LENGTH_MEASURE(1.E-07).asDouble()` returns 1.0E-7. `getTypeName()` gives the defined type.
- `UnsetParam` and `DerivedParam` each have a single instance (`INSTANCE`).
