#!/bin/sh
# Builds and runs the whole JUnit suite.
cd "$(dirname "$0")"
./build.sh || exit 1
java -cp "out/main:out/test:lib/*" org.junit.runner.JUnitCore rescue.ModelAndValidationTest rescue.ServiceTest rescue.FileHandlingTest rescue.ConcurrencyTest rescue.ConsoleUITest
