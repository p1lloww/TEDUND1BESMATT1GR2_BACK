/**
 * Identity and Access module (D16).
 *
 * <p>Owns UserAccount (login, password hash, mandatory password change), Role and
 * authentication. A UserAccount references the professor by id only, without
 * accessing the Academic Structure tables.
 */
package br.edu.ucsal.as.scea.identity;
