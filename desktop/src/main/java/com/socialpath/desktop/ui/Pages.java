package com.socialpath.desktop.ui;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ScrollPane;

/** Finds the scrolled page a node is on. */
final class Pages {

    private Pages() {
    }

    static void scrollToTop(Node node) {
        for (Parent parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof ScrollPane scroll) {
                scroll.setVvalue(0);
            }
        }
    }
}
