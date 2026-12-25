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

import java.util.Collections;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.artifact.repository.ArtifactRepository;
import org.apache.maven.artifact.repository.MavenArtifactRepository;
import org.apache.maven.artifact.repository.layout.DefaultRepositoryLayout;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.project.DefaultProjectBuildingRequest;
import org.apache.maven.project.MavenProject;
import org.apache.maven.project.ProjectBuilder;
import org.apache.maven.project.ProjectBuildingResult;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.eclipse.aether.RepositorySystem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RepositoryUtilsTest {

    @Test
    void modulesWithTheSameRepositoriesShareTheProjectOfADependency() throws Exception {
        MavenProject first = module("https://localhost/a");
        MavenProject second = new MavenProject();
        second.setRemoteArtifactRepositories(first.getRemoteArtifactRepositories());
        MavenProject otherRepositories = module("https://localhost/b");

        MavenSession session = mock(MavenSession.class);
        when(session.getProjectBuildingRequest()).thenReturn(new DefaultProjectBuildingRequest());
        when(session.getRepositorySession()).thenReturn(new DefaultRepositorySystemSession());
        when(session.getCurrentProject()).thenReturn(first, second, otherRepositories);

        ProjectBuilder projectBuilder = mock(ProjectBuilder.class);
        when(projectBuilder.build(any(Artifact.class), anyBoolean(), any())).thenAnswer(i -> {
            ProjectBuildingResult result = mock(ProjectBuildingResult.class);
            when(result.getProject()).thenReturn(new MavenProject());
            return result;
        });

        RepositoryUtils utils = new RepositoryUtils(projectBuilder, mock(RepositorySystem.class), () -> session);
        MavenProject dependency = utils.getMavenProjectFromRepository(artifact("compile"));

        assertSame(dependency, utils.getMavenProjectFromRepository(artifact("test")));
        assertNotSame(dependency, utils.getMavenProjectFromRepository(artifact("compile")));
    }

    private static MavenProject module(String url) {
        ArtifactRepository repository =
                new MavenArtifactRepository("central", url, new DefaultRepositoryLayout(), null, null);
        MavenProject project = new MavenProject();
        project.setRemoteArtifactRepositories(Collections.singletonList(repository));
        return project;
    }

    private static Artifact artifact(String scope) {
        return new DefaultArtifact("g", "a", "1", scope, "jar", null, new DefaultArtifactHandler("jar"));
    }
}
