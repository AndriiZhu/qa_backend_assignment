package com.abnamro.assignment.support;

import static io.qameta.allure.util.ResultsUtils.PARENT_SUITE_LABEL_NAME;
import static io.qameta.allure.util.ResultsUtils.SUB_SUITE_LABEL_NAME;
import static io.qameta.allure.util.ResultsUtils.SUITE_LABEL_NAME;
import static io.qameta.allure.util.ResultsUtils.createParentSuiteLabel;
import static io.qameta.allure.util.ResultsUtils.createSubSuiteLabel;
import static io.qameta.allure.util.ResultsUtils.createSuiteLabel;

import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Story;
import io.qameta.allure.model.Label;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Builds the three-level tree of the Allure "Suites" tab from annotations the test classes already
 * have: parent suite from the top-level class's {@code @Epic}, suite from its {@code @DisplayName}
 * (the endpoint) and sub-suite from the {@code @Story} of a {@code @Nested} class.
 *
 * <p>Allure has no annotation for suites, and its JUnit adapter always sets the suite to the
 * display name of the innermost class. Groups with the same name in different classes ("with
 * invalid data") would then merge into one suite, so this extension replaces the adapter's suite
 * labels.
 */
public final class AllureSuiteLabels implements BeforeEachCallback {

  private static final Set<String> SUITE_LABEL_NAMES =
      Set.of(PARENT_SUITE_LABEL_NAME, SUITE_LABEL_NAME, SUB_SUITE_LABEL_NAME);

  @Override
  public void beforeEach(ExtensionContext context) {
    Class<?> testClass = context.getRequiredTestClass();
    Class<?> topLevelClass = topLevelClassOf(testClass);
    Story group = testClass.getAnnotation(Story.class);

    Allure.getLifecycle()
        .updateTestCase(
            result -> {
              List<Label> labels = result.getLabels();
              labels.removeIf(label -> SUITE_LABEL_NAMES.contains(label.getName()));
              labels.add(createParentSuiteLabel(requiredEpic(topLevelClass)));
              labels.add(createSuiteLabel(requiredDisplayName(topLevelClass)));
              if (group != null) {
                labels.add(createSubSuiteLabel(group.value()));
              }
            });
  }

  private static Class<?> topLevelClassOf(Class<?> testClass) {
    Class<?> current = testClass;
    while (current.getEnclosingClass() != null) {
      current = current.getEnclosingClass();
    }
    return current;
  }

  private static String requiredEpic(Class<?> topLevelClass) {
    Epic epic = topLevelClass.getAnnotation(Epic.class);
    if (epic == null) {
      throw new IllegalStateException(topLevelClass.getSimpleName() + " needs an @Epic");
    }
    return epic.value();
  }

  private static String requiredDisplayName(Class<?> topLevelClass) {
    DisplayName displayName = topLevelClass.getAnnotation(DisplayName.class);
    if (displayName == null) {
      throw new IllegalStateException(topLevelClass.getSimpleName() + " needs a @DisplayName");
    }
    return displayName.value();
  }
}
