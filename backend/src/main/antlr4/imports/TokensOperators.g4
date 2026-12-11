// MIRROR of m.model.air-*/src/app/features/editors/ruletree-editors/shared/grammar/TokensOperators.g4
// Sync from frontend on grammar changes; do not edit independently.

lexer grammar TokensOperators;

options {
	language = Java;
}

import TokensTypes;

// --------------------------------------
// General
// NB!!! If the added token does not appear in the
// grammar then please delete the contents of the generated package to force the generation
// --------------------------------------

BASED_ON
:
	'basedOn' ID?
;

ACTIVATES
:
	'#' ID?
;

IMPLIES
:
	'->' ID?
;

IMPLIES_AS_DEFAULT
:
	':->' ID?
;

ONLY_WITH
:
	'onlyWith' ID?
;


NOT_WITH
:
	'<!>' ID?
;

REMOVES
:
	'removes' ID?
;

READONLY
:
	'readonly' ID?
;

EQUIVALENT
:
	'<->' ID?
;

SHOW_HINT
:
	'showHint' ID?
;

MAKE_MANDATORY
:
	'makeMandatory' ID?
;

SET_USER_INPUT
:
	'setUserInput' ID?
;

BUNDLE_CONTAINS
:
	'bundleContains' ID?
;

CARDINALITY
:
	'cardinality' ID?
;

SET_GLOBAL_WORKFLOW
:
	'setGlobalWorkflow' ID?
;

SET_INVISIBLE
:
	'setInvisible' ID?
;

// --------------------------------------
// TextModules
// --------------------------------------

TEXT_INCLUDE
:
	'textIncl' ID?
;

TEXT_BOX
:
	'textBox' ID?
;

// --------------------------------------
// Logic
// --------------------------------------

// BACKEND ADDITION (not in upstream/frontend grammar): unary negation of a single
// condition reference, so the AI can emit a ConditionalStateNode with negated=true.
// The frontend toggles `negated` through its UI instead of the grammar.
LOGIC_NOT
:
	'not' ID?
;

LOGIC_OR_SPLITTER
:
	'|split' ID?
;

LOGIC_AND_SPLITTER
:
	'&split' ID?
;

LOGIC_XOR_SPLITTER
:
	'^split' ID?
;

LOGIC_OR_MERGER
:
	'|merge' ID?
;

LOGIC_AND_MERGER
:
	'&merge' ID?
;

LOGIC_XOR_MERGER
:
	'^merge' ID?
;

// --------------------------------------
// Numeric
// --------------------------------------

NUM_ADD
:
	'+' ID?
;

NUM_SUBTRACT
:
	'-' ID?
;

NUM_MULTIPLY
:
	'*' ID?
;

NUM_DIVIDE
:
	'/' ID?
;

NUM_SQRT
:
	'sqrt' ID?
;

NUM_SQUARE
:
	'**' ID?
;

NUM_CONCAT
:
	'concat' ID?
;

NUM_CEIL
:
	'ceil' ID?
;

NUM_FLOOR
:
	'floor' ID?
;

NUM_EXTRACT
:
	'extract' ID?
;

NUM_ASSIGN_DATE
:
	'assignDate' ID?
;

NUM_ADD_DATE
:
	'addDate' ID?
;

NUM_DIFF_DATE
:
	'diffDate' ID?
;

NUM_DATE_TODAY
:
	'dateToday' ID?
;

NUM_AVG
:
	'avg' ID?
;

// --------------------------------------
// Input
// --------------------------------------

DEFAULT
:
	':=' ID?
;

CONST
:
	'const' ID?
;

USER_INPUT
:
	'userInput' ID?
;

WORKFLOW_CONST
:
	'workflowConst' ID?
;
// --------------------------------------
// Compare
// --------------------------------------

GREATER
:
	'>' ID?
;

GREATEREQUAL
:
	'>=' ID?
;

LESS
:
	'<' ID?
;

LESSEQUAL
:
	'<=' ID?
;

EQUAL
:
	'=' ID?
;

NOTEQUAL
:
	'!=' ID?
;

// --------------------------------------
// Multi-Module
// --------------------------------------

INFLUENCES
:
	'influences' ID?
;

MULTI_CARDINALITY
:
	'?cardinality' ID?
;

MULTI_CONSISTS_OF
:
	'?consists' ID?
;

MULTI_SET_VALUE
:
	'?set' ID?
;

MULTI_ASSIGN_VALUE
:
	'?asgn' ID?
;

MULTI_CORRESPOND
:
	'?mcor' ID?
;

MULTI_SUM
:
	'?sum' ID?
;

MULTI_MIN
:
	'?min' ID?
;

MULTI_MAX
:
	'?max' ID?
;

MULTI_COUNT
:
	'?count' ID?
;

MULTI_MEAN
:
	'?mean' ID?
;
