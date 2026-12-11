#!/bin/sh
# Compiles and runs the Android-free logic tests. Needs only a JDK.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
SRC=app/src/main/java/com/dealertools/callerpopup
javac -d "$OUT" $SRC/LeadParser.java $SRC/PhoneNumbers.java tests/LeadParserTest.java
java -cp "$OUT" LeadParserTest
