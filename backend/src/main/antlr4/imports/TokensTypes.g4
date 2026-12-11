// MIRROR of m.model.air-*/src/app/features/editors/ruletree-editors/shared/grammar/TokensTypes.g4
// Sync from frontend on grammar changes; do not edit independently.
//
// BACKEND DIVERGENCE: the CHAR and UUID fragments below are extended to permit
//   - uppercase letters inside names (e.g. $c_1TB_, $v_USB-C_)
//   - underscores inside names (e.g. $v_max_voltage_)
// The upstream grammar only handles UUID literals (lowercase hex + hyphens), but the
// backend needs to lex LLM-friendly identifiers like `1TB`, `8GB`, `max_voltage`.
// The first and last UUID char must still be non-underscore so the closing '_' of the
// ID delimiter stays unambiguous.

lexer grammar TokensTypes;

options {
	language = Java;
}

// --------------------------------------
// GENERAL
// --------------------------------------

BR_OPEN
:
	'('
;

BR_CLOSE
:
	')'
;

SPLIT
:
	':'
;

fragment
ID
:
	'_' UUID '_'
	| '"' QUOTED_NAME '"'
;

fragment
QUOTED_NAME
:
	~["\r\n]*
;

fragment
UUID
:
	(CHAR | DIGIT | '-')
	(
		(CHAR | DIGIT | '-' | '_')*
		(CHAR | DIGIT | '-')
	)?
;

WS
:
	[ \t\n\r]+ -> skip
;

fragment
CHAR
:
	[a-zA-Z]
;

fragment
DIGIT
:
	[0-9]
;

// --------------------------------------
// NODES
// --------------------------------------

VAR
:
	'$v' ID?
;

CHARACTERISTIC
:
	'$c' ID?
;

FEATURE
:
	'$f' ID?
;

DIRECTORY
:
	'$d' ID?
;

UNIT_PRODUCT
:
	'$p' ID?
;

UNIT_PRODUCT_DEFINITION
:
	'$pdef' ID?
;

UNIT_PRODUCT_FINDER
:
	'$pf' ID?
;

UNIT_PRODUCT_FINDER_DEFINITION
:
	'$pfdef' ID?
;

UNIT_MODULE
:
	'$m' ID?
;

UNIT_MODULE_DEFINITION
:
	'$mdef' ID?
;

UNIT_TEXT
:
	'$t' ID?
;

UNIT_BEDINGUNGSELEMENT
:
	'$b' ID?
;

UNIT_BEDINGUNGSELEMENT_DEFINITION
:
	'$bdef' ID?
;

UNIT_OFFERPARAM
:
	'$o' ID?
;

BOX
:
	'box' ID?
;

COMMENT
:
	'comment' ID?
;

ERROR
:
	'$e' ID?
;
