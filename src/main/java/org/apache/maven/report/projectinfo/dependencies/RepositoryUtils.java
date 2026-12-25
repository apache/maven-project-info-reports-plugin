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

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Provider;
import javax.inject.Singleton;

import java.lang.ref.Reference;
import java.lang.ref.SoftReference;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.project.DefaultProjectBuildingRequest;
import org.apache.maven.project.MavenProject;
import org.apache.maven.project.ProjectBuilder;
import org.apache.maven.project.ProjectBuildingException;
import org.apache.maven.project.ProjectBuildingRequest;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.SessionData;
import org.eclipse.aether.resolution.ArtifactRequest;
import org.eclipse.aether.resolution.ArtifactResolutionException;
import org.eclipse.aether.resolution.ArtifactResult;

/**
 * Utility methods to play with repository.
 *
 * @version $Id$
 * @since 2.1
 */
@Named
@Singleton
public class RepositoryUtils {

    private final ProjectBuilder projectBuilder;

    private final RepositorySystem repositorySystem;

    private final Provider<MavenSession> sessionProvider;

    /**
     * The class constructor.
     *
     * @param projectBuilder {@link ProjectBuilder}
     * @param repositorySystem the maven resolver repository system
     * @param sessionProvider the maven session provider
     */
    @Inject
    public RepositoryUtils(
            ProjectBuilder projectBuilder, RepositorySystem repositorySystem, Provider<MavenSession> sessionProvider) {
        this.projectBuilder = projectBuilder;
        this.repositorySystem = repositorySystem;
        this.sessionProvider = sessionProvider;
    }

    /**
     * @param artifact not null
     * @throws ArtifactResolutionException if any
     */
    public void resolve(Artifact artifact) throws ArtifactResolutionException {

        MavenSession session = sessionProvider.get();
        MavenProject project = session.getCurrentProject();

        ArtifactRequest request = new ArtifactRequest(
                org.apache.maven.RepositoryUtils.toArtifact(artifact), project.getRemoteProjectRepositories(), null);
        ArtifactResult result = repositorySystem.resolveArtifact(session.getRepositorySession(), request);

        artifact.setFile(result.getArtifact().getFile());
        artifact.setResolved(true);
    }

    /**
     * Get the <code>Maven project</code> from the repository depending the <code>Artifact</code> given.
     * The project is shared by all reports of the build, so it must not be changed.
     *
     * @param artifact an artifact
     * @return the Maven project for the given artifact
     * @throws ProjectBuildingException if any
     */
    public MavenProject getMavenProjectFromRepository(Artifact artifact) throws ProjectBuildingException {

        MavenSession session = sessionProvider.get();
        MavenProject module = session.getCurrentProject();

        // the repositories decide where the POM and its parents come from
        Object key = Arrays.asList(artifact.getId(), module.getRemoteProjectRepositories());
        Map<Object, Reference<MavenProject>> projects = getProjects(session);
        Reference<MavenProject> reference = projects.get(key);
        MavenProject project = reference == null ? null : reference.get();
        if (project == null) {
            boolean allowStubModel = !"pom".equals(artifact.getType());

            ProjectBuildingRequest buildingRequest =
                    new DefaultProjectBuildingRequest(session.getProjectBuildingRequest());
            buildingRequest.setRemoteRepositories(module.getRemoteArtifactRepositories());
            buildingRequest.setProcessPlugins(false);

            project = projectBuilder
                    .build(artifact, allowStubModel, buildingRequest)
                    .getProject();
            projects.put(key, new SoftReference<>(project));
        }
        return project;
    }

    /**
     * The modules of a build mostly share their dependencies, so the projects are kept for the whole build, but only
     * as long as the memory is not needed.
     */
    @SuppressWarnings("unchecked")
    private static Map<Object, Reference<MavenProject>> getProjects(MavenSession session) {
        SessionData data = session.getRepositorySession().getData();
        String key = RepositoryUtils.class.getName() + ".projects";
        data.set(key, null, new ConcurrentHashMap<>());
        return (Map<Object, Reference<MavenProject>>) data.get(key);
    }
}
