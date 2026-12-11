// MIRROR of m.model.air-*/src/app/features/editors/ruletree-editors/shared/grammar/Runtime.g4
// Sync from frontend on grammar changes; do not edit independently.

grammar Runtime;

options {
	language = Java;
}

import TokensOperators, TokensTypes;

exp
:
	(
		BR_OPEN baseExp BR_CLOSE
	)
	| baseExp
;

baseExp
:
	basedOn
	| activates
	| implies
	| impliesAsDefault
	| notWith
	| onlyWith
	| equivalent
	| defaultAssignment
	| showHint
	| numericCompare
	| standaloneNode
	| influences
	| consistsOf
	| setsComplex
	| sets
	| includes
	| setCardinality
	| runtimeOnlyBaseExp
	| makeMandatory
	| setInvisible
	| setUserInput
	| bundleContains
	| removes
	| readonly
	| setGlobalWorkflow
;

runtimeOnlyBaseExp
:
	multiModuleNumericExp
	| multiModuleMixedExp
	| numericOperand
	| logicExpLeft
	| logicExpRight
	| numericMerger
	| numericExp
;

standaloneNode
:
	(
		BOX
		| CHARACTERISTIC
		| FEATURE
		| DIRECTORY
		| COMMENT
		| unit
	) EOF
;

unit
:
	UNIT_PRODUCT
	| UNIT_PRODUCT_DEFINITION
	| UNIT_MODULE
	| UNIT_MODULE_DEFINITION
	| UNIT_TEXT
	| UNIT_BEDINGUNGSELEMENT
	| UNIT_BEDINGUNGSELEMENT_DEFINITION
	| UNIT_OFFERPARAM
	| UNIT_PRODUCT_FINDER_DEFINITION
	| UNIT_PRODUCT_FINDER
;

setCardinality
:
	BR_OPEN MULTI_CARDINALITY logicExpLeft? SPLIT UNIT_PRODUCT? BR_CLOSE
;

numericCompareOperator
:
	EQUAL
	| NOTEQUAL
	| GREATER
	| GREATEREQUAL
	| LESS
	| LESSEQUAL
;

numericOperator0
:
	NUM_DATE_TODAY
;

numericOperator1
:
	NUM_SQRT
	| NUM_SQUARE
	| NUM_CEIL
	| NUM_FLOOR
	| NUM_EXTRACT
;

numericOperator2
:
	NUM_SUBTRACT
	| NUM_DIVIDE
	| NUM_ASSIGN_DATE
	| NUM_ADD_DATE
	| NUM_DIFF_DATE
;

numericOperatorDirected
:
	NUM_ADD
	| NUM_MULTIPLY
;

numericOperatorX
:
	NUM_CONCAT
	| NUM_AVG
;

numericOperand
:
	CONST
	| VAR
	| UNIT_OFFERPARAM
;

numericExp
:
	(
		BR_OPEN numericOperator1 numericExpPart? BR_CLOSE
	)
	|
	(
		BR_OPEN numericOperator2 numericExpPart? numericExpPart? BR_CLOSE
	)
	|
	(
		BR_OPEN numericOperatorDirected numericExpPart* BR_CLOSE
	)
;

numericTerminalExp
:
	numericOperator0
	|
    (
		BR_OPEN numericOperator0 BR_CLOSE
	)
;

numericMerger
:
	numericOperatorX
	|
	(
		BR_OPEN numericOperatorX numericExpPart* BR_CLOSE
	)
;

numericCompare
:
	BR_OPEN numericCompareOperator numericOperand? SPLIT
	(
		numericExpPart
		| multiModuleNumericExp
		| multiModuleMixedExp
		| numericMerger
	)? BR_CLOSE
;

numericExpPart
:
	numericExp
	| numericTerminalExp
	| numericOperand
;

multiModuleNumericExp
:
	BR_OPEN multiModuleNumericOperator VAR* BR_CLOSE
;

multiModuleMixedExp
:
	BR_OPEN multiModuleMixedOperator (VAR|CHARACTERISTIC)* BR_CLOSE
;

multiModuleMixedOperator
:
MULTI_COUNT
;

multiModuleNumericOperator
:
	MULTI_MEAN
	| MULTI_MAX
	| MULTI_MIN
	| MULTI_SUM
;

logicSplitter
:
	LOGIC_OR_SPLITTER
	| LOGIC_AND_SPLITTER
	| LOGIC_XOR_SPLITTER
;

logicMerger
:
	LOGIC_OR_MERGER
	| LOGIC_AND_MERGER
	| LOGIC_XOR_MERGER
;

logicExpBase
:
	CHARACTERISTIC
	| FEATURE
	| DIRECTORY
	| UNIT_BEDINGUNGSELEMENT
	| UNIT_PRODUCT
	| UNIT_MODULE
	| numericCompare
	| UNIT_PRODUCT_FINDER
	| negation
;

// BACKEND ADDITION — see LOGIC_NOT in TokensOperators.g4. Negates a single condition
// reference (sets negated=true on its ConditionalStateNode/RuletreeReferenceNode).
// VAR is accepted only so the visitor can reject it with a clear message — numeric
// variables have no negated flag; use a comparison instead.
negation
:
	BR_OPEN LOGIC_NOT
	(
		CHARACTERISTIC
		| FEATURE
		| DIRECTORY
		| UNIT_BEDINGUNGSELEMENT
		| UNIT_PRODUCT
		| UNIT_MODULE
		| VAR
	) BR_CLOSE
;

bundleLogicExpBase
:
	CHARACTERISTIC
	| FEATURE
;

logicExpLeft
:
	logicExpBase
	| logicMerger
	| VAR
	| CONST
	|
	(
		BR_OPEN logicMerger logicExpLeft* BR_CLOSE
	)
;

logicExpRight
:
	logicExpBase
	| defaultAssignment
	| logicSplitter
	| VAR
	|
	(
		BR_OPEN logicSplitter logicExpRight* BR_CLOSE
	)
;

bundleLogicExpRight
:
	bundleLogicExpBase
	| defaultAssignment
	| logicSplitter
	|
	(
		BR_OPEN logicSplitter bundleLogicExpRight* BR_CLOSE
	)
;

implies
:
	BR_OPEN IMPLIES
	(
		logicExpLeft
	)? SPLIT logicExpRight? BR_CLOSE
;

impliesAsDefault
:
	BR_OPEN IMPLIES_AS_DEFAULT
	(
		logicExpLeft
	)? SPLIT logicExpRight? BR_CLOSE
;

setGlobalWorkflow
:
	BR_OPEN SET_GLOBAL_WORKFLOW (logicExpLeft)? SPLIT WORKFLOW_CONST? BR_CLOSE
;

basedOn
:
	BR_OPEN BASED_ON
	(
		UNIT_PRODUCT_DEFINITION
		| UNIT_MODULE_DEFINITION
		| UNIT_PRODUCT_FINDER_DEFINITION
	)? SPLIT
	(
		UNIT_MODULE?
		|
		(
			BR_OPEN UNIT_MODULE+ BR_CLOSE
		)?
	) BR_CLOSE
;

featureOrFolderOnly
:
	(
		FEATURE
		| DIRECTORY
	)
	| BR_OPEN
	(
		FEATURE
		| DIRECTORY
	)+ BR_CLOSE
;

characteristicsOnly
:
	(
		CHARACTERISTIC
	)
	| BR_OPEN
	(
		CHARACTERISTIC
	)+ BR_CLOSE
;

activates
:
	BR_OPEN ACTIVATES logicExpLeft? SPLIT featureOrFolderOnly? BR_CLOSE
;

notWith
:
	BR_OPEN NOT_WITH logicExpLeft? SPLIT logicExpRight? BR_CLOSE
;

removes
:
	BR_OPEN REMOVES logicExpLeft? SPLIT characteristicsOnly? BR_CLOSE
;

readonly
:
	BR_OPEN READONLY logicExpLeft? SPLIT featureOrFolderOnly? BR_CLOSE
;

onlyWith
:
	BR_OPEN ONLY_WITH  logicExpLeft? SPLIT characteristicsOnly? BR_CLOSE
;

equivalent
:
	BR_OPEN EQUIVALENT logicExpLeft? SPLIT logicExpRight? BR_CLOSE
;

hintTarget
:
	VAR
	| FEATURE
	| CHARACTERISTIC
	| DIRECTORY
	|
	(
		BR_OPEN hintTarget hintTarget+ BR_CLOSE
	)
;

showHint
:
	BR_OPEN SHOW_HINT logicExpLeft? SPLIT hintTarget? BR_CLOSE
;

makeMandatoryTarget:
	(
		FEATURE
	)
	| BR_OPEN
	(
		FEATURE
	)+ BR_CLOSE
;


makeMandatory:
	BR_OPEN MAKE_MANDATORY logicExpLeft? SPLIT makeMandatoryTarget? BR_CLOSE
;

setInvisibleTarget
:
	FEATURE
	| CHARACTERISTIC
	| DIRECTORY
	|
	(
		BR_OPEN setInvisibleTarget setInvisibleTarget+ BR_CLOSE
	)
;

setInvisible
:
	BR_OPEN SET_INVISIBLE logicExpLeft? SPLIT setInvisibleTarget? BR_CLOSE
;

setUserInputTarget:
	(
		VAR
	)
	| BR_OPEN
	(
		VAR
	)+ BR_CLOSE
;

setUserInput:
	BR_OPEN SET_USER_INPUT logicExpLeft? SPLIT setUserInputTarget? BR_CLOSE
;

bundleContains
:
	BR_OPEN BUNDLE_CONTAINS CHARACTERISTIC? SPLIT bundleLogicExpRight? BR_CLOSE
;

defaultAssignment
:
	BR_OPEN DEFAULT VAR? SPLIT defaultTarget? BR_CLOSE
;

defaultTarget
:
	USER_INPUT
	| CONST
	| VAR
	| numericExp
	| numericTerminalExp
	| numericMerger
	|
	(
		BR_OPEN VAR USER_INPUT BR_CLOSE
	)
	|
	(
		BR_OPEN CONST USER_INPUT BR_CLOSE
	)
	|
	(
		BR_OPEN USER_INPUT CONST BR_CLOSE
	)
	|
	(
		BR_OPEN USER_INPUT VAR BR_CLOSE
	)
;

influences
:
	BR_OPEN INFLUENCES UNIT_PRODUCT_DEFINITION? SPLIT
	(
		UNIT_PRODUCT?
		|
		(
			BR_OPEN UNIT_PRODUCT+ BR_CLOSE
		)
	) BR_CLOSE
;

consistsOf
:
	BR_OPEN MULTI_CONSISTS_OF UNIT_PRODUCT_DEFINITION? SPLIT
	(
		UNIT_PRODUCT?
		|
		(
			BR_OPEN UNIT_PRODUCT+ BR_CLOSE
		)
	) BR_CLOSE
;

mmdefine
:
	MULTI_ASSIGN_VALUE
	| MULTI_SET_VALUE
	| MULTI_CORRESPOND
;

setsComplex
:
	BR_OPEN mmdefine logicExpLeft? SPLIT CHARACTERISTIC? BR_CLOSE
;


sets
:
	BR_OPEN mmdefine
	(
		VAR
		| FEATURE
	)? SPLIT
	(
		VAR
		| FEATURE
	)? BR_CLOSE
;

includes
:
	BR_OPEN TEXT_INCLUDE logicExpLeft? SPLIT
	(
		UNIT_TEXT
		| TEXT_BOX
	)? BR_CLOSE
;
