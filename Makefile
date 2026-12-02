INPUT ?= entrada.in
JAVAC ?= javac
JAVA ?= java

.PHONY: build run clean test

build: Principal.class

Principal.class: Principal.java
	@$(JAVAC) --release 17 -encoding UTF-8 Principal.java

run: build
	@$(JAVA) Principal "$(INPUT)"

clean:
	@rm -f Principal*.class

test: build
	@set -eu; for entrada in testes/*.in; do \
	  temporario=$$(mktemp); \
	  if $(JAVA) Principal "$$entrada" > "$$temporario" && cmp -s "$${entrada%.in}.out" "$$temporario"; then \
	    printf '%s: OK\n' "$$entrada"; rm -f "$$temporario"; \
	  else diff -u "$${entrada%.in}.out" "$$temporario" || true; rm -f "$$temporario"; exit 1; fi; \
	done
