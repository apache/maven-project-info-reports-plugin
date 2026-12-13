/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.report.projectinfo.dependencies;

import java.util.ArrayList;
import java.util.List;

import org.apache.maven.artifact.Artifact;

/**
 * Builds {@link DependencyNode} trees for tests; the node constructor is package-private.
 */
public final class DependencyNodes {

    private DependencyNodes() {}

    /**
     * @param project the artifact of the project itself, the root of the tree
     * @param children the direct dependencies of the project, each a leaf
     * @return the root node
     */
    public static DependencyNode tree(Artifact project, Artifact... children) {
        DependencyNode root = new DependencyNode(null, project, false);
        List<DependencyNode> nodes = new ArrayList<>();
        for (Artifact child : children) {
            nodes.add(new DependencyNode(root, child, child.isOptional()));
        }
        root.setChildren(nodes);
        return root;
    }
}
