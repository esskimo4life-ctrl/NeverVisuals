package dev.nevervisuals.base.trait;

@FunctionalInterface
public interface Producer<T> {
   T create();
}
