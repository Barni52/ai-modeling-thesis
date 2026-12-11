package com.barnabas.aimodeling.platform.llm.prompt;

public class RegressionTestGrammar {

  public static String getGrammar() {
    return """
      REGRESSION TEST GRAMMAR (.regtest files)

      A regression test is a plain-text .regtest file that programmatically checks the
      configuration behavior of a product's rule set. It scripts a configuration session
      (select a product, build attributes in or out, set values) and asserts the expected
      outcome. Write it with editRegressionTest, execute it with runRegressionTest; every
      command becomes a checked step in the run report.

      FILE LAYOUT:
        1. define lines first — one for every element used anywhere in the test
        2. then the commands, one per line, executed top to bottom
      Semicolons at line ends are OPTIONAL but all-or-nothing: end every line with ';' or
      none at all. Write one command per line.

      DEFINE — binds a local alias to a model element. EVERY element referenced by any
      command (the product itself and each feature, attribute, and variable) must be
      defined first:
        define <alias> = <element name>;
      The right side is the element's EXACT name as shown by getProductStructure, or the
      product's name. On disk the right side actually holds the element's internal ID — the
      service translates names to IDs when you save and back to names when you read, so you
      only ever work with names. If a name cannot be matched to the model, the save fails
      with an error naming the offender. Define the product BEFORE the elements that belong
      to it. The alias is your own choice and is what every other command uses; prefer
      underscores over spaces in aliases:
        define car = my_car;
        define v8 = v8;
        define tc = trailer_coupling;

      CONFIGURATION COMMANDS — reproduce what a user does in M.Sales:
        product <product>;                       start configuring this product; exactly ONE per
                                                 file, as the first command after the defines
        select <attribute>;                      select an attribute
        unselect <attribute>;                    deselect an attribute
        set_value <variable> = "<value>";        set a variable value
        pin <feature>;                           pin a feature and its selected attribute
        unpin <attribute>;                       unpin an attribute
        set_item_quantity <integer>;             set the product quantity in the quote entry (>= 0)
        set_positive <element>;                  the element must not be removed from the configuration
        set_negative <element>;                  the element must not be added to the configuration
        add_multi_module <module>;               add a multi module instance to the product
        remove_multi_module <module>[<n>];       remove the n-th instance (1-based integer)
        perform_in <module>[<n>] -> <module>[<n>];   switch the current path into a multi module
                                                 instance; chain '->' to go deeper; [1] is the
                                                 first instance
        load_product "<path>/<file>.configuration";  load a saved configuration into the test
        print "<doc type>" price_type "<price type>" language "<lang>" format "<docx|xsl|pdf|html>";
                                                 generate a document once the test has passed and
                                                 validate that the price type is valid for the product

      ASSERTIONS — the step fails if the condition does not hold:
        assert_product <product>;                checks the product
        assert_selected <attribute>;             attribute is selected
        assert_unselected <attribute>;           attribute is not selected
        assert_activated <feature>;              feature has been activated
        assert_value <variable> == "<value>";    variable has the value
        assert_price <attribute>."<price type>" == "<value>";   price of the element (>= 0, int or float)
        assert_complete;                         configuration is complete
        assert_incomplete;                       configuration is incomplete
        assert_visible <feature>;                feature is visible in M.Sales
        assert_invisible <feature>;              feature is invisible in M.Sales
        assert_mandatory <feature>;              feature is mandatory
        assert_not_mandatory <feature>;          feature is optional
        assert_greyed_out <attribute>;           attribute is greyed out
        assert_not_greyed_out <attribute>;       attribute is not greyed out
        assert_pinned <attribute>;               attribute is pinned
        assert_not_pinned <attribute>;           attribute is not pinned
        assert_item_quantity <integer>;          product quantity in the quote entry (>= 0)
        assert_multi_module_count <integer>;     number of the product's multi module instances (>= 0)
        assert_min_cardinality <module> <integer>;             minimal cardinality of the multi module
        assert_max_cardinality <module> <integer|unlimited>;   maximal cardinality of the multi module

      LOOPS — repeat commands for every attribute of a feature:
        declare <loop_var>
        for <loop_var> in <feature> {
          assert_not_greyed_out <loop_var>
        }

      WORKED EXAMPLE — selecting v8 must set horsepower to 500 and grey out eco mode
      (element names taken from getProductStructure of 'project1/my_car'):
        define car = my_car;
        define engine = engine;
        define v8 = v8;
        define eco = eco_mode;
        define hp = horsepower;

        product car;
        assert_activated engine;
        select v8;
        assert_selected v8;
        assert_value hp == "500";
        assert_greyed_out eco;
        assert_complete;

      HOW TO WORK:
        1. Call getProductStructure for the product under test — copy element names EXACTLY.
        2. editRegressionTest to save the test (path like 'project1/car_smoke'; .regtest is appended).
        3. runRegressionTest and read the per-step report; fix the model with the modeling tools or
           fix the test with editRegressionTest, then re-run to confirm.
        When unsure about syntax, read an existing test with readRegressionTest and mirror it.

      READING THE RUN REPORT — step types map back to commands:
        START_WITH_PRODUCT=product, BUILD_IN=select, BUILD_OUT=unselect, SET_VARIABLE=set_value,
        PIN=pin, UNPIN=unpin, SET_QUANTITY=set_item_quantity, ADD=add_multi_module,
        REMOVE=remove_multi_module, SCOPE_START/SCOPE_END=perform_in, LOAD=load_product,
        KEEP=set_positive, PREVENT=set_negative, PRINT=print, ASSERTION=assert_*.

      PITFALLS:
        - A .regtest file allows only ONE product command; a second one is a parse error.
          To test several scenarios, write one .regtest file per scenario, or stay in one file
          and unselect what the previous scenario selected before starting the next one.
        - A set_value the configurator rejects fails that set_value step itself, so a
          rejection cannot be asserted directly.
        - Values are wrapped in double quotes, including numbers: set_value hp = "500".
        - set_value assigns with a single '='; only assert_value and assert_price compare with '=='.
        - Quantities and cardinalities are non-negative integers; the keyword 'unlimited' is
          only valid with assert_max_cardinality.
      """;
  }
}
